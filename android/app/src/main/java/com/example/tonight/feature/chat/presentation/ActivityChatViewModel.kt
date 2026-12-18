package com.example.tonight.feature.chat.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.chat.domain.model.ChatEvent
import com.example.tonight.feature.chat.domain.model.ChatException
import com.example.tonight.feature.chat.domain.model.ChatFailure
import com.example.tonight.feature.chat.domain.model.ChatMessage
import com.example.tonight.feature.chat.domain.model.ChatRejection
import com.example.tonight.feature.chat.domain.model.ChatSender
import com.example.tonight.feature.chat.domain.model.isValidChatText
import com.example.tonight.feature.chat.domain.usecase.ActivityChatUseCase
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.GetOtherProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import java.util.UUID
import javax.inject.Inject

@Serializable
data class ActivityChatRoute(val activityId: Long, val activityTitle: String)

enum class ChatStatus { Connecting, Connected, Reconnecting, Forbidden, Unauthorized }
enum class SendProblem { Blocked, Invalid, Rejected, Unconfirmed }

data class ActivityChatUiState(
    val status: ChatStatus = ChatStatus.Connecting,
    val messages: List<ChatMessage> = emptyList(),
    val authorNames: Map<UUID, String> = emptyMap(),
    val draft: String = "",
    val sending: Boolean = false,
    val sendProblem: SendProblem? = null,
    val browsingHistory: Boolean = false,
    val hasOlder: Boolean = false,
    val loadingOlder: Boolean = false,
    val olderFailed: Boolean = false,
) {
    val canSend: Boolean
        get() = status == ChatStatus.Connected && !sending && !loadingOlder && !browsingHistory && draft.trim().isValidChatText()
}

@HiltViewModel
class ActivityChatViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val chat: ActivityChatUseCase,
    session: SessionManager,
    private val getProfile: GetOtherProfileUseCase,
) : ViewModel() {
    private val route = savedState.toRoute<ActivityChatRoute>()
    val activityTitle = route.activityTitle
    val currentUserId = session.account.value?.userId

    private val state = MutableStateFlow(ActivityChatUiState())
    val uiState = state.asStateFlow()
    private var connection: Job? = null
    private var olderRequest: Job? = null
    private var sendTimeout: Job? = null
    private var sender: ChatSender? = null
    private var pendingText: String? = null
    private var beforeId: Long? = null
    private var syncedThrough: Long? = null
    private val loadingAuthors = mutableSetOf<UUID>()

    fun processCommand(command: ActivityChatCommand) {
        when (command) {
            ActivityChatCommand.Start -> start()
            ActivityChatCommand.Stop -> stop()
            ActivityChatCommand.Reconnect -> reconnect()
            ActivityChatCommand.ReturnToLatest -> returnToLatest()
            ActivityChatCommand.LoadOlder -> loadOlder()
            is ActivityChatCommand.EditDraft -> editDraft(command.text)
            ActivityChatCommand.Send -> send()
            is ActivityChatCommand.LoadAuthor -> loadAuthor(command.authorId)
        }
    }

    private fun start() {
        if (connection?.isActive == true || state.value.status in deniedStatuses) return
        connection = viewModelScope.launch {
            var retryDelay = 1_000L
            var refreshSession = false
            while (isActive) {
                val failure = try {
                    if (refreshSession) chat.history(route.activityId)
                    runConnection { retryDelay = 1_000L }
                    ChatFailure.Unavailable
                } catch (error: ChatException) {
                    error.failure
                }
                sender = null
                interruptSend()
                if (failure == ChatFailure.Forbidden || refreshSession && failure == ChatFailure.Unauthorized) {
                    deny(failure)
                    return@launch
                }
                refreshSession = failure == ChatFailure.Unauthorized
                state.update { it.copy(status = ChatStatus.Reconnecting) }
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(15_000L)
            }
        }
        state.update { it.copy(status = if (syncedThrough == null) ChatStatus.Connecting else ChatStatus.Reconnecting) }
    }

    private fun stop() {
        connection?.cancel()
        connection = null
        sender = null
        olderRequest?.cancel()
        olderRequest = null
        interruptSend()
        state.update { it.copy(loadingOlder = false) }
    }

    private fun reconnect() {
        stop()
        start()
    }

    private suspend fun runConnection(onReady: () -> Unit) = coroutineScope {
        val joined = CompletableDeferred<Unit>()
        var ready = false
        val socket = launch {
            chat.connect(route.activityId).collect { event ->
                when (event) {
                    is ChatEvent.Joined -> {
                        if (!joined.complete(Unit)) throw ChatException(ChatFailure.InvalidResponse)
                        launch {
                            syncHistory()
                            sender = event.sender
                            ready = true
                            onReady()
                            state.update { it.copy(status = ChatStatus.Connected) }
                        }
                    }
                    is ChatEvent.Message -> {
                        if (!joined.isCompleted) throw ChatException(ChatFailure.InvalidResponse)
                        receive(event.value)
                        if (ready) syncedThrough = maxOf(syncedThrough ?: 0L, event.value.id)
                    }
                    is ChatEvent.Rejected -> {
                        if (pendingText != null) {
                            finishSend(when (event.reason) {
                                ChatRejection.Blocked -> SendProblem.Blocked
                                ChatRejection.Invalid -> SendProblem.Invalid
                                ChatRejection.Other -> SendProblem.Rejected
                            })
                        }
                    }
                }
            }
        }
        if (withTimeoutOrNull(12_000) { joined.await() } == null) {
            throw ChatException(ChatFailure.Unavailable)
        }
        socket.join()
    }

    private fun returnToLatest() {
        stop()
        beforeId = null
        syncedThrough = null
        state.update { ActivityChatUiState(draft = it.draft, sendProblem = it.sendProblem) }
        start()
    }

    private suspend fun syncHistory() {
        if (state.value.browsingHistory) return
        val lastKnownId = syncedThrough
        var cursor: Long? = null
        val loaded = mutableListOf<ChatMessage>()
        do {
            val page = chat.history(route.activityId, cursor)
            if (lastKnownId == null) beforeId = page.nextBeforeId
            loaded += page.messages
            cursor = page.nextBeforeId
            // After a reconnect, follow the cursor until the previous contiguous history is reached.
        } while (lastKnownId != null && cursor != null && cursor > lastKnownId && loaded.size <= HISTORY_LIMIT)

        merge(loaded)
        syncedThrough = state.value.messages.firstOrNull()?.id ?: 0L
        state.update { it.copy(hasOlder = beforeId != null) }
    }

    private fun loadOlder() {
        val cursor = beforeId ?: return
        if (state.value.sending || state.value.status != ChatStatus.Connected || olderRequest?.isActive == true) return
        olderRequest = viewModelScope.launch {
            state.update { it.copy(loadingOlder = true, olderFailed = false) }
            try {
                val page = chat.history(route.activityId, cursor)
                beforeId = page.nextBeforeId
                merge(page.messages, loadingOlder = true)
                state.update { it.copy(hasOlder = beforeId != null) }
            } catch (error: ChatException) {
                if (error.failure == ChatFailure.Forbidden || error.failure == ChatFailure.Unauthorized) {
                    stop()
                    deny(error.failure)
                } else {
                    state.update { it.copy(olderFailed = true) }
                }
            } finally {
                state.update { it.copy(loadingOlder = false) }
            }
        }
    }

    private fun editDraft(text: String) {
        if (pendingText == null) state.update { it.copy(draft = text, sendProblem = null) }
    }

    private fun send() {
        val current = state.value
        if (!current.canSend) return
        val text = current.draft.trim()
        if (sender?.send(text) != true) {
            state.update { it.copy(sendProblem = SendProblem.Unconfirmed) }
            reconnect()
            return
        }
        pendingText = text
        state.update { it.copy(sending = true, sendProblem = null) }
        sendTimeout = viewModelScope.launch {
            delay(12_000)
            reconnect()
        }
    }

    private fun receive(message: ChatMessage) {
        if (state.value.browsingHistory) return
        val messages = state.value.messages
        val index = messages.binarySearch { message.id.compareTo(it.id) }
        if (index >= 0) return
        val updated = messages.toMutableList()
        updated.add(-index - 1, message)
        applyWindow(updated, loadingOlder = false)
        if (message.authorId == currentUserId && message.text == pendingText) finishSend(null)
    }

    private fun merge(messages: List<ChatMessage>, loadingOlder: Boolean = false) {
        val current = state.value.messages
        val ordered = (1 until messages.size).all { messages[it - 1].id > messages[it].id }
        val disjoint = current.isEmpty() || messages.isEmpty() || current.last().id > messages.first().id
        val merged = if (ordered && disjoint) {
            current + messages
        } else {
            (current + messages).distinctBy(ChatMessage::id).sortedByDescending(ChatMessage::id)
        }
        applyWindow(merged, loadingOlder)
    }

    private fun applyWindow(merged: List<ChatMessage>, loadingOlder: Boolean) {
        val current = state.value
        val overflow = merged.size > HISTORY_LIMIT
        // The API pages backwards only. Keep the end being read and make the live edge reachable.
        val window = when {
            !overflow -> merged
            loadingOlder -> merged.takeLast(HISTORY_LIMIT)
            else -> merged.take(HISTORY_LIMIT)
        }
        if (overflow && !loadingOlder) beforeId = window.last().id
        state.value = current.copy(
            messages = window,
            browsingHistory = current.browsingHistory || (overflow && loadingOlder),
            hasOlder = beforeId != null,
        )
    }

    private fun interruptSend() {
        if (pendingText != null) finishSend(SendProblem.Unconfirmed)
    }

    private fun finishSend(problem: SendProblem?) {
        sendTimeout?.cancel()
        sendTimeout = null
        pendingText = null
        state.update { it.copy(sending = false, sendProblem = problem, draft = if (problem == null) "" else it.draft) }
    }

    private fun deny(failure: ChatFailure) {
        val status = if (failure == ChatFailure.Forbidden) ChatStatus.Forbidden else ChatStatus.Unauthorized
        state.value = ActivityChatUiState(status = status)
    }

    private fun loadAuthor(authorId: UUID) {
        if (authorId in state.value.authorNames || !loadingAuthors.add(authorId)) return
        viewModelScope.launch {
            try {
                val result = getProfile(authorId)
                if (result is ProfileResult.Success && state.value.status !in deniedStatuses) {
                    state.update { it.copy(authorNames = it.authorNames + (authorId to result.data.displayName)) }
                }
            } finally {
                loadingAuthors.remove(authorId)
            }
        }
    }

    private companion object {
        const val HISTORY_LIMIT = 300
        val deniedStatuses = setOf(ChatStatus.Forbidden, ChatStatus.Unauthorized)
    }
}

sealed interface ActivityChatCommand {
    data object Start : ActivityChatCommand
    data object Stop : ActivityChatCommand
    data object Reconnect : ActivityChatCommand
    data object ReturnToLatest : ActivityChatCommand
    data object LoadOlder : ActivityChatCommand
    data class EditDraft(val text: String) : ActivityChatCommand
    data object Send : ActivityChatCommand
    data class LoadAuthor(val authorId: UUID) : ActivityChatCommand
}
