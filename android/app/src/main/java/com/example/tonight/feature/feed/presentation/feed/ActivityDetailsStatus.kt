package com.example.tonight.feature.feed.presentation.feed

import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import java.time.Instant
import java.util.UUID

internal enum class ActivityDetailsStatus(val allowsParticipation: Boolean = false) {
    Cancelled,
    InProgress,
    Finished,
    Organizer,
    Confirmed(allowsParticipation = true),
    Waitlisted(allowsParticipation = true),
    Guest(allowsParticipation = true),
}

internal val ActivityDetails.endInstant: Instant
    get() = (endsAt ?: startsAt.plusHours(2)).toInstant()

internal fun ActivityDetails.canOpenChat(userId: UUID?): Boolean =
    userId != null && cancelledAt == null &&
        (organizerId == userId || participationState == ActivityParticipation.Confirmed)

internal fun ActivityDetailsUiState.Content.statusFor(userId: UUID?, now: Instant): ActivityDetailsStatus {
    return if (cancellationConfirmed) ActivityDetailsStatus.Cancelled else details.statusFor(userId, now)
}

internal fun ActivityDetails.statusFor(userId: UUID?, now: Instant): ActivityDetailsStatus = when {
    cancelledAt != null -> ActivityDetailsStatus.Cancelled
    !now.isBefore(endInstant) -> ActivityDetailsStatus.Finished
    !now.isBefore(startsAt.toInstant()) -> ActivityDetailsStatus.InProgress
    organizerId == userId -> ActivityDetailsStatus.Organizer
    participationState == ActivityParticipation.Confirmed -> ActivityDetailsStatus.Confirmed
    participationState == ActivityParticipation.Waitlisted -> ActivityDetailsStatus.Waitlisted
    else -> ActivityDetailsStatus.Guest
}
