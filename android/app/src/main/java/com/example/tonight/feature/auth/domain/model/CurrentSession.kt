package com.example.tonight.feature.auth.domain.model

import java.util.UUID

data class CurrentSession(
    val userId: UUID,
    val sessionId: UUID,
    val isAdmin: Boolean = false,
)
