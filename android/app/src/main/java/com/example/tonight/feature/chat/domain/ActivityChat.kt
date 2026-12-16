package com.example.tonight.feature.chat.domain

import com.example.tonight.feature.auth.domain.session.SessionManager
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

internal data class ChatMessage(
    val id: Long,
    val authorId: UUID,
    val text: String,
    val createdAt: Instant,
)

internal data class ChatHistory(val messages: List<ChatMessage>, val nextBeforeId: Long?)

internal enum class ChatFailure { Unauthorized, Forbidden, Unavailable, InvalidResponse }
internal enum class ChatRejection { Blocked, Invalid, Other }

internal class ChatException(val failure: ChatFailure) : Exception()

internal fun interface ChatSender {
    fun send(text: String): Boolean
}

internal sealed interface ChatEvent {
    data class Joined(val sender: ChatSender) : ChatEvent
    data class Message(val value: ChatMessage) : ChatEvent
    data class Rejected(val reason: ChatRejection) : ChatEvent
}

internal interface ActivityChatRepository {
    suspend fun history(token: String, activityId: Long, beforeId: Long?): ChatHistory
    fun connect(token: String, activityId: Long): Flow<ChatEvent>
}

internal class ActivityChatUseCase @Inject constructor(
    private val repository: ActivityChatRepository,
    private val session: SessionManager,
) {
    suspend fun history(activityId: Long, beforeId: Long? = null): ChatHistory {
        return session.requestWithAccessToken<ChatHistory?>(null) { token ->
            try {
                repository.history(token, activityId, beforeId)
            } catch (error: ChatException) {
                if (error.failure == ChatFailure.Unauthorized) null else throw error
            }
        } ?: throw missingSession()
    }

    suspend fun connect(activityId: Long): Flow<ChatEvent> {
        val token = session.currentAccessToken() ?: throw missingSession()
        return repository.connect(token, activityId)
    }

    private fun missingSession(): ChatException = ChatException(
        if (session.account.value == null) ChatFailure.Unauthorized else ChatFailure.Unavailable,
    )
}

internal const val MAX_CHAT_TEXT_LENGTH = 4000

internal fun String.isValidChatText(): Boolean =
    isNotBlank() && codePointCount(0, length) <= MAX_CHAT_TEXT_LENGTH
