package com.example.tonight.feature.feed.data.mapper

import com.example.tonight.feature.feed.data.remote.ActivityListItemResponseDto
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import java.time.OffsetDateTime

fun ActivityListItemResponseDto.toEntity(): ActivityListItem {
    return ActivityListItem(
        id = this.id,
        title = this.title,
        categoryId = this.categoryId,
        categoryName = this.categoryName,
        startsAt = OffsetDateTime.parse(this.startsAt),
        capacity = this.capacity,
        availablePlaces = this.availablePlaces
    )
}
