package com.example.tonight.feature.feed.data.mapper

import com.example.tonight.feature.feed.data.remote.ActivityDetailsResponseDto
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityInterest
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import java.time.OffsetDateTime
import java.util.UUID

fun ActivityDetailsResponseDto.toEntity(): ActivityDetails {
    return ActivityDetails(
        id = this.id,
        organizerId = UUID.fromString(this.organizerId),
        categoryId = this.categoryId,
        categoryName = this.categoryName,
        cityId = this.cityId,
        cityName = this.cityName,
        title = this.title,
        description = this.description,
        locationText = this.locationText,
        startsAt = OffsetDateTime.parse(this.startsAt),
        endsAt = this.endsAt?.let(OffsetDateTime::parse),
        capacity = this.capacity,
        cancelledAt = this.cancelledAt?.let(OffsetDateTime::parse),
        confirmedCount = this.confirmedCount,
        availablePlaces = this.availablePlaces,
        participationState = this.participationState?.toActivityParticipation(),
        interests = this.interests.map { ActivityInterest(it.id, it.name) },
    )
}

fun String.toActivityParticipation(): ActivityParticipation = when (this) {
    "confirmed" -> ActivityParticipation.Confirmed
    "waitlisted" -> ActivityParticipation.Waitlisted
    else -> throw IllegalArgumentException("Unknown activity participation state")
}
