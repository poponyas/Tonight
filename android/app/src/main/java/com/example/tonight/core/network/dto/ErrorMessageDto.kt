package com.example.tonight.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
class ErrorMessageDto(
    @SerialName("error") val error: String,
    @SerialName("message") val message: String
)
