package com.example.tonight.feature.feed.presentation.feed

import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.OffsetDateTime
import java.util.UUID

class ActivityDetailsStatusTest {

    private val organizer = UUID.fromString("93dd6881-8c43-4dd2-9f22-3559865eec4f")
    private val participant = UUID.fromString("fde61205-a0c7-421c-bd7f-7d3509ad8416")
    private val start = OffsetDateTime.parse("2030-01-01T10:00:00+03:00")
    private val end = start.plusHours(1)
    private val details = ActivityDetails(
        id = 1,
        organizerId = organizer,
        categoryId = 1,
        categoryName = "Category",
        cityId = 1,
        cityName = "City",
        title = "Activity",
        description = null,
        locationText = "Address",
        startsAt = start,
        endsAt = end,
        capacity = 2,
        cancelledAt = null,
        confirmedCount = 1,
        availablePlaces = 1,
        participationState = ActivityParticipation.Confirmed,
    )

    @Test
    fun cancellationWinsOverTimeAndOrganizer() {
        val cancelled = details.copy(cancelledAt = start.minusHours(1))

        assertEquals(ActivityDetailsStatus.Cancelled, cancelled.statusFor(organizer, start.toInstant()))
        assertEquals(ActivityDetailsStatus.Cancelled, cancelled.statusFor(organizer, end.toInstant()))
    }

    @Test
    fun cancellationStaysVisibleIfDetailsRefreshFailsAfterConfirmation() {
        val state = ActivityDetailsUiState.Content(details, cancellationConfirmed = true, hasRefreshError = true)

        assertEquals(ActivityDetailsStatus.Cancelled, state.statusFor(organizer, start.minusSeconds(1).toInstant()))
    }

    @Test
    fun startAndEndBoundariesWinOverParticipation() {
        assertEquals(ActivityDetailsStatus.InProgress, details.statusFor(organizer, start.toInstant()))
        assertEquals(ActivityDetailsStatus.Finished, details.statusFor(participant, end.toInstant()))
        assertEquals(
            ActivityDetailsStatus.Finished,
            details.copy(endsAt = null).statusFor(organizer, start.plusHours(2).toInstant()),
        )
    }

    @Test
    fun upcomingActivityUsesOrganizerThenRegistrationState() {
        val now = start.minusSeconds(1).toInstant()
        val queued = details.copy(participationState = ActivityParticipation.Waitlisted)
        val guest = details.copy(participationState = null)

        assertEquals(ActivityDetailsStatus.Organizer, details.statusFor(organizer, now))
        assertEquals(ActivityDetailsStatus.Confirmed, details.statusFor(participant, now))
        assertEquals(ActivityDetailsStatus.Waitlisted, queued.statusFor(participant, now))
        assertEquals(ActivityDetailsStatus.Guest, guest.statusFor(participant, now))
    }
}
