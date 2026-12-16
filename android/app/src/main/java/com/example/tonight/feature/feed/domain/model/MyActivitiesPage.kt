package com.example.tonight.feature.feed.domain.model

enum class MyActivitiesScope {
    Confirmed,
    Organized,
    Waitlisted,
    History,
}

data class MyActivity(
    val activity: ActivityListItem,
    val isCancelled: Boolean? = null,
)

data class MyActivitiesPage(
    val items: List<MyActivity>,
    val nextOffset: Int?,
)
