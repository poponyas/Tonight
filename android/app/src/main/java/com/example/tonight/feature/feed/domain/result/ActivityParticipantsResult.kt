package com.example.tonight.feature.feed.domain.result

import com.example.tonight.feature.feed.domain.model.ActivityParticipantsPage

sealed interface ActivityParticipantsResult {
    data class Success(val data: ActivityParticipantsPage) : ActivityParticipantsResult

    enum class Error : ActivityParticipantsResult {
        InvalidRequest,
        Unauthorized,
        NotFound,
        Connection,
        Server,
        InvalidResponse,
    }
}
