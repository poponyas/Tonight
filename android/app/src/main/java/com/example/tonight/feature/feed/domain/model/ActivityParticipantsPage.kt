package com.example.tonight.feature.feed.domain.model

data class ActivityParticipantsPage(
    val items: List<ActivityParticipant>,
    val limit: Int,
    val offset: Int,
    val hasMore: Boolean,
)
