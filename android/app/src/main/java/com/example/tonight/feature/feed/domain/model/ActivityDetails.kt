package com.example.tonight.feature.feed.domain.model

import java.time.OffsetDateTime
import java.util.UUID

data class ActivityDetails(
    val id: Long,
    val organizerId: UUID,
    val categoryId: Long,
    val categoryName: String,
    val cityId: Long,
    val cityName: String,
    val title: String,
    val description: String?,
    val locationText: String,
    val startsAt: OffsetDateTime,
    val endsAt: OffsetDateTime?,
    val capacity: Int,
    val cancelledAt: OffsetDateTime?,
    val confirmedCount: Long,
    val availablePlaces: Long,
    val participationState: ActivityParticipation?,
    val interests: List<ActivityInterest> = emptyList(),
)

data class ActivityInterest(val id: Long, val name: String)
