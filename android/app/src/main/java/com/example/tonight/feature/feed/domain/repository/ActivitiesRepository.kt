package com.example.tonight.feature.feed.domain.repository

import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityPage
import com.example.tonight.feature.feed.domain.model.ActivityParticipantsPage
import com.example.tonight.feature.feed.domain.result.ActivityResult

interface ActivitiesRepository {

    suspend fun getActivities(
        accessToken: String,
        query: ActivityCatalogQuery,
        categoryId: Long,
        limit: Int,
        offset: Int,
    ): ActivityResult<ActivityPage>

    suspend fun getActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityResult<ActivityDetails>

    suspend fun getActivityParticipants(
        accessToken: String,
        activityId: Long,
        limit: Int,
        offset: Int,
    ): ActivityResult<ActivityParticipantsPage>
}
