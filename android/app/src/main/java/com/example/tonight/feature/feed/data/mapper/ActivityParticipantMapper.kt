package com.example.tonight.feature.feed.data.mapper

import com.example.tonight.feature.feed.data.remote.ActivityParticipantResponseDto
import com.example.tonight.feature.feed.domain.model.ActivityParticipant
import java.time.OffsetDateTime
import java.util.UUID

fun ActivityParticipantResponseDto.toEntity(): ActivityParticipant {
    return ActivityParticipant(
        userId = UUID.fromString(this.userId),
        displayName = this.displayName,
        avatarUrl = this.avatarUrl,
        avatarUrlExpiresAt = this.avatarUrlExpiresAt?.let(OffsetDateTime::parse),
    )
}
