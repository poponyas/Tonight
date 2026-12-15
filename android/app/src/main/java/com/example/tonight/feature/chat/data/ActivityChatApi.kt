package com.example.tonight.feature.chat.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

internal interface ActivityChatApi {
    @GET("activities/{activityId}/chat/messages")
    suspend fun history(
        @Header("Authorization") authorization: String,
        @Path("activityId") activityId: Long,
        @Query("before_id") beforeId: Long?,
    ): Response<ChatHistoryDto>
}

@Serializable
internal data class ChatHistoryDto(
    val messages: List<ChatMessageDto>,
    @SerialName("has_more") val hasMore: Boolean,
    @SerialName("next_before_id") val nextBeforeId: Long,
)

@Serializable
internal data class ChatMessageDto(
    val id: Long,
    @SerialName("user_id") val authorId: String,
    @SerialName("room_id") val roomId: Long,
    val text: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
internal data class ChatEventDto(
    val type: String,
    val message: ChatMessageDto? = null,
    val error: ChatErrorDto? = null,
)

@Serializable
internal data class ChatErrorDto(val error: String)

@Serializable
internal data class SendChatMessageDto(val text: String)
