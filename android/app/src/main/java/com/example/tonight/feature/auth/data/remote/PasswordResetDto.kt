package com.example.tonight.feature.auth.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class PasswordResetStartDto(val email: String)
@Serializable data class PasswordResetStartResponseDto(val message: String)
@Serializable data class PasswordResetCompleteDto(val email: String, val code: String, @SerialName("new_password") val newPassword: String)
