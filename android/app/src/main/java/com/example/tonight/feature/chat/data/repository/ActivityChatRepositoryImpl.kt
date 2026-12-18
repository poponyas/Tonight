package com.example.tonight.feature.chat.data.repository

import com.example.tonight.feature.chat.data.remote.ActivityChatApi
import com.example.tonight.feature.chat.data.remote.ChatEventDto
import com.example.tonight.feature.chat.data.remote.ChatMessageDto
import com.example.tonight.feature.chat.data.remote.SendChatMessageDto
import com.example.tonight.feature.chat.domain.model.ChatEvent
import com.example.tonight.feature.chat.domain.model.ChatException
import com.example.tonight.feature.chat.domain.model.ChatFailure
import com.example.tonight.feature.chat.domain.model.ChatHistory
import com.example.tonight.feature.chat.domain.model.ChatMessage
import com.example.tonight.feature.chat.domain.model.ChatRejection
import com.example.tonight.feature.chat.domain.repository.ActivityChatRepository
import java.io.IOException
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import retrofit2.Retrofit

class ActivityChatRepositoryImpl @Inject constructor(
    private val api: ActivityChatApi,
    private val retrofit: Retrofit,
    private val client: OkHttpClient,
) : ActivityChatRepository {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun history(token: String, activityId: Long, beforeId: Long?): ChatHistory {
        return decodeResponse {
            val response = api.history("Bearer $token", activityId, beforeId)
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                throw ChatException(httpFailure(response.code()))
            }
            val page = response.body() ?: throw ChatException(ChatFailure.InvalidResponse)
            val messages = page.messages.map { it.toMessage(activityId) }
            require(messages.zipWithNext().all { (first, second) -> first.id > second.id })
            require(beforeId == null || messages.all { it.id < beforeId })
            require(!page.hasMore || page.nextBeforeId == messages.lastOrNull()?.id)
            ChatHistory(messages, page.nextBeforeId.takeIf { page.hasMore })
        }
    }

    override fun connect(token: String, activityId: Long): Flow<ChatEvent> = callbackFlow {
        val url = checkNotNull(retrofit.baseUrl().resolve("activities/$activityId/chat/ws"))
        val request = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
        val socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val event = try {
                    decodeResponse {
                        val frame = json.decodeFromString<ChatEventDto>(text)
                        when (frame.type) {
                            "joined" -> ChatEvent.Joined { message ->
                                webSocket.send(json.encodeToString(SendChatMessageDto(message)))
                            }
                            "message" -> ChatEvent.Message(requireNotNull(frame.message).toMessage(activityId))
                            "error" -> ChatEvent.Rejected(when (requireNotNull(frame.error).error) {
                                "message_blocked" -> ChatRejection.Blocked
                                "invalid_message" -> ChatRejection.Invalid
                                else -> ChatRejection.Other
                            })
                            else -> throw ChatException(ChatFailure.InvalidResponse)
                        }
                    }
                } catch (error: ChatException) {
                    close(error)
                    return
                }
                if (trySend(event).isFailure) close(ChatException(ChatFailure.Unavailable))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                // 1008 can also mean the token expired. Recheck access via authenticated HTTP.
                close(ChatException(ChatFailure.Unavailable))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                response?.body?.close()
                close(ChatException(httpFailure(response?.code)))
            }
        })
        awaitClose { if (!socket.close(1000, null)) socket.cancel() }
    }
}

private fun httpFailure(code: Int?): ChatFailure = when (code) {
    401 -> ChatFailure.Unauthorized
    403 -> ChatFailure.Forbidden
    else -> ChatFailure.Unavailable
}

private val postgresTimestamp = DateTimeFormatterBuilder()
    .append(DateTimeFormatter.ISO_LOCAL_DATE)
    .appendLiteral(' ')
    .append(DateTimeFormatter.ISO_LOCAL_TIME)
    .appendOffset("+HH:mm:ss", "Z")
    .toFormatter()

fun ChatMessageDto.toMessage(activityId: Long): ChatMessage {
    require(id > 0 && roomId == activityId)
    return ChatMessage(id, UUID.fromString(authorId), text, OffsetDateTime.parse(createdAt, postgresTimestamp).toInstant())
}

private inline fun <T> decodeResponse(block: () -> T): T = try {
    block()
} catch (_: DateTimeParseException) {
    throw ChatException(ChatFailure.InvalidResponse)
} catch (_: IllegalArgumentException) {
    throw ChatException(ChatFailure.InvalidResponse)
} catch (_: IOException) {
    throw ChatException(ChatFailure.Unavailable)
}
