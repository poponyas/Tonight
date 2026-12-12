package com.example.tonight.feature.feed.domain.result

import com.example.tonight.feature.feed.domain.model.ActivityPage

sealed interface ActivitiesResult {
    data class Success(val data: ActivityPage) : ActivitiesResult
    enum class Error : ActivitiesResult{
        InvalidRequest,
        Unauthorized,
        Connection,
        Server,
        InvalidResponse
    }
}
