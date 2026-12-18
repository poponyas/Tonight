package com.example.tonight.feature.chat.domain.model

import java.time.Instant
import java.util.UUID

data class ChatMessage(
    val id: Long,
    val authorId: UUID,
    val text: String,
    val createdAt: Instant,
)

data class ChatHistory(val messages: List<ChatMessage>, val nextBeforeId: Long?)

enum class ChatFailure { Unauthorized, Forbidden, Unavailable, InvalidResponse }
enum class ChatRejection { Blocked, Invalid, Other }

class ChatException(val failure: ChatFailure) : Exception()

fun interface ChatSender {
    fun send(text: String): Boolean
}

sealed interface ChatEvent {
    data class Joined(val sender: ChatSender) : ChatEvent
    data class Message(val value: ChatMessage) : ChatEvent
    data class Rejected(val reason: ChatRejection) : ChatEvent
}

const val MAX_CHAT_TEXT_LENGTH = 4000

fun String.isValidChatText(): Boolean =
    isNotBlank() && codePointCount(0, length) <= MAX_CHAT_TEXT_LENGTH
