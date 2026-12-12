package com.example.tonight.feature.feed.domain.model

import java.time.OffsetDateTime
import java.util.UUID

data class ActivityParticipant(
    val userId: UUID,
    val displayName: String,
    val avatarUrl: String?,
    val avatarUrlExpiresAt: OffsetDateTime?,
)
