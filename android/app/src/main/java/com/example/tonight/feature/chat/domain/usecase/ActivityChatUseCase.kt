package com.example.tonight.feature.chat.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.chat.domain.model.ChatEvent
import com.example.tonight.feature.chat.domain.model.ChatException
import com.example.tonight.feature.chat.domain.model.ChatFailure
import com.example.tonight.feature.chat.domain.model.ChatHistory
import com.example.tonight.feature.chat.domain.repository.ActivityChatRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ActivityChatUseCase @Inject constructor(
    private val repository: ActivityChatRepository,
    private val session: SessionManager,
) {
    suspend fun history(activityId: Long, beforeId: Long? = null): ChatHistory {
        return session.requestWithAccessToken<ChatHistory?>(null, onFailure = { throw missingSession() }) { token ->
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
