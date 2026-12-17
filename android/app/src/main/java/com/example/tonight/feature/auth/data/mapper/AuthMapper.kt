package com.example.tonight.feature.auth.data.mapper

import com.example.tonight.feature.auth.data.remote.AuthTokensResponseDto
import com.example.tonight.feature.auth.data.remote.CurrentSessionDto
import com.example.tonight.feature.auth.data.remote.StartRegistrationResponseDto
import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.model.CurrentSession
import com.example.tonight.feature.auth.domain.model.RegistrationAttempt
import java.time.OffsetDateTime
import java.util.UUID

fun StartRegistrationResponseDto.toRegistrationAttempt(email: String): RegistrationAttempt =
    RegistrationAttempt(
        email = email,
        token = registrationToken,
        expiresAt = OffsetDateTime.parse(expiresAt).toInstant(),
        codeExpiresAt = OffsetDateTime.parse(codeExpiresAt).toInstant(),
        resendAfterSeconds = resendAfterSeconds,
    )

fun CurrentSessionDto.toCurrentSession(): CurrentSession =
    CurrentSession(
        userId = UUID.fromString(userId),
        sessionId = UUID.fromString(sessionId),
        isAdmin = role == "admin",
    )

fun AuthTokensResponseDto.toSession(): AuthSession {
    require(accessToken.isNotBlank() && refreshToken.isNotBlank())
    return AuthSession(
        userId = UUID.fromString(userId),
        accessToken = accessToken,
        accessTokenExpiresAt = OffsetDateTime.parse(accessTokenExpiresAt).toInstant(),
        refreshToken = refreshToken,
        refreshTokenExpiresAt = OffsetDateTime.parse(refreshTokenExpiresAt).toInstant(),
    )
}
