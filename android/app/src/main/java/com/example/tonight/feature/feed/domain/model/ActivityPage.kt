package com.example.tonight.feature.feed.domain.model

data class ActivityPage(
    val items: List<ActivityListItem>,
    val limit: Int,
    val offset: Int,
    val hasMore: Boolean
)
