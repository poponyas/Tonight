package com.example.tonight.feature.feed.domain.model

import java.time.OffsetDateTime

data class ActivityListItem(
    val id: Long,
    val title: String,
    val categoryId: Long,
    val categoryName: String,
    val startsAt: OffsetDateTime,
    val capacity: Int,
    val availablePlaces: Long,
)
