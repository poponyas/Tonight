package com.example.tonight.feature.auth.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
class StartRegistrationRequestDto(
    @SerialName("email") val email: String,
    @SerialName("password") val password: String
)

@Serializable
class StartRegistrationResponseDto(
    @SerialName("registration_token") val registrationToken: String,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("code_expires_at") val codeExpiresAt: String,
    @SerialName("resend_after_seconds") val resendAfterSeconds: Int,
)

@Serializable
class VerifyCodeRequestDto(
    @SerialName("registration_token") val registrationToken: String,
    @SerialName("code") val code: String,
)

@Serializable
class ResendCodeRequestDto(
    @SerialName("registration_token") val registrationToken: String
)

@Serializable
class CompleteRegistrationRequestDto(
    @SerialName("registration_token") val registrationToken: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("city_id") val cityId: Long,
    @SerialName("interest_ids") val interestIds: List<Long>,
)
