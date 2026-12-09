package com.example.tonight.core.network

import com.example.tonight.core.network.dto.ErrorMessageDto
import kotlinx.serialization.json.Json

fun parseErrorCode(body: String?): String? {
    if (body == null) return null
    val errorDto = Json.decodeFromString<ErrorMessageDto>(body)
    return errorDto.error
}
