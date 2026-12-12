package com.example.tonight.feature.feed.domain.result

import com.example.tonight.feature.feed.domain.model.ActivityDetails

sealed interface ActivityDetailsResult {
    data class Success(val data: ActivityDetails) : ActivityDetailsResult

    enum class Error : ActivityDetailsResult {
        InvalidRequest,
        Unauthorized,
        NotFound,
        Connection,
        Server,
        InvalidResponse,
    }
}
