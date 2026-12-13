package com.example.tonight.feature.feed.domain.model

import java.time.OffsetDateTime

data class NewActivity(
    val title: String,
    val description: String?,
    val cityId: Long,
    val categoryId: Long,
    val interestIds: List<Long>,
    val locationText: String,
    val startsAt: OffsetDateTime,
    val endsAt: OffsetDateTime?,
    val capacity: Int,
)
