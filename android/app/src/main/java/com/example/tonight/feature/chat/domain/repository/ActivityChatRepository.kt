package com.example.tonight.feature.chat.domain.repository

import com.example.tonight.feature.chat.domain.model.ChatEvent
import com.example.tonight.feature.chat.domain.model.ChatHistory
import kotlinx.coroutines.flow.Flow

interface ActivityChatRepository {
    suspend fun history(token: String, activityId: Long, beforeId: Long?): ChatHistory
    fun connect(token: String, activityId: Long): Flow<ChatEvent>
}
