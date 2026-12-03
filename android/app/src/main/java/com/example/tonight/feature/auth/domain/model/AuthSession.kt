package com.example.tonight.feature.auth.domain.model

import java.time.Instant
import java.util.UUID

class AuthSession(
    val userId: UUID,
    val accessToken: String,
    val accessTokenExpiresAt: Instant,
    val refreshToken: String,
    val refreshTokenExpiresAt: Instant,
)
