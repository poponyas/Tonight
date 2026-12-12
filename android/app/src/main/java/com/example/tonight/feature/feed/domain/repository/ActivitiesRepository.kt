package com.example.tonight.feature.feed.domain.repository

import com.example.tonight.feature.feed.domain.result.ActivitiesResult
import com.example.tonight.feature.feed.domain.result.ActivityDetailsResult
import com.example.tonight.feature.feed.domain.result.ActivityParticipantsResult

interface ActivitiesRepository {

    suspend fun getActivities(
        accessToken: String,
        cityId: Long,
        limit: Int,
        offset: Int,
    ): ActivitiesResult

    suspend fun getActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityDetailsResult

    suspend fun getActivityParticipants(
        accessToken: String,
        activityId: Long,
        limit: Int,
        offset: Int,
    ): ActivityParticipantsResult
}
