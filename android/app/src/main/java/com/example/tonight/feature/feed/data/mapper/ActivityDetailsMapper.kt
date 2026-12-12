package com.example.tonight.feature.feed.data.mapper

import com.example.tonight.feature.feed.data.remote.ActivityDetailsResponseDto
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import java.time.OffsetDateTime
import java.util.UUID

fun ActivityDetailsResponseDto.toEntity(): ActivityDetails {
    return ActivityDetails(
        id = this.id,
        organizerId = UUID.fromString(this.organizerId),
        categoryName = this.categoryName,
        cityName = this.cityName,
        title = this.title,
        description = this.description,
        locationText = this.locationText,
        startsAt = OffsetDateTime.parse(this.startsAt),
        endsAt = this.endsAt?.let { OffsetDateTime.parse(it) },
        capacity = this.capacity,
        cancelledAt = this.cancelledAt?.let { OffsetDateTime.parse(it) },
        confirmedCount = this.confirmedCount,
        availablePlaces = this.availablePlaces,
        participationState = this.participationState,
    )
}
