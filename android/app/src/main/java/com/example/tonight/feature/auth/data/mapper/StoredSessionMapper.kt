package com.example.tonight.feature.auth.data.mapper

import com.example.tonight.feature.auth.data.local.StoredSession
import com.example.tonight.feature.auth.domain.model.AuthSession
import java.time.OffsetDateTime
import java.util.UUID

internal fun StoredSession.toSession(): AuthSession {
    require(accessToken.isNotBlank() && refreshToken.isNotBlank())
    return AuthSession(
        userId = UUID.fromString(userId),
        accessToken = accessToken,
        accessTokenExpiresAt = OffsetDateTime.parse(accessTokenExpiresAt).toInstant(),
        refreshToken = refreshToken,
        refreshTokenExpiresAt = OffsetDateTime.parse(refreshTokenExpiresAt).toInstant(),
    )
}

internal fun AuthSession.toStoredSession(): StoredSession = StoredSession(
    userId = userId.toString(),
    accessToken = accessToken,
    accessTokenExpiresAt = accessTokenExpiresAt.toString(),
    refreshToken = refreshToken,
    refreshTokenExpiresAt = refreshTokenExpiresAt.toString(),
)
