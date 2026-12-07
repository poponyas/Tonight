package com.example.tonight.feature.auth.domain.model

import java.time.Instant

class RegistrationAttempt(
    val email: String,
    val token: String,
    val expiresAt: Instant,
    val codeExpiresAt: Instant,
    val resendAfterSeconds: Int,
)
