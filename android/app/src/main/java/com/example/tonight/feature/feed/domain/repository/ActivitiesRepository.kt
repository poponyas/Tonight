package com.example.tonight.feature.feed.domain.repository

import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.feature.feed.domain.model.ActivityPage
import com.example.tonight.feature.feed.domain.model.ActivityParticipantsPage
import com.example.tonight.feature.feed.domain.model.ActivityPatch
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import com.example.tonight.feature.feed.domain.model.MyActivitiesScope
import com.example.tonight.feature.feed.domain.model.NewActivity
import com.example.tonight.feature.feed.domain.result.ActivityResult

interface ActivitiesRepository {

    suspend fun cancelActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityResult<Unit>

    suspend fun updateActivity(
        accessToken: String,
        activityId: Long,
        patch: ActivityPatch,
    ): ActivityResult<Unit>

    suspend fun createActivity(
        accessToken: String,
        activity: NewActivity,
    ): ActivityResult<Long>

    suspend fun getActivities(
        accessToken: String,
        query: ActivityCatalogQuery,
        categoryId: Long,
        limit: Int,
        offset: Int,
    ): ActivityResult<ActivityPage>

    suspend fun getRecommendations(accessToken: String): ActivityResult<List<ActivityListItem>>

    suspend fun getMyActivities(
        accessToken: String,
        scope: MyActivitiesScope,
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

    suspend fun joinActivity(
        accessToken: String,
        activityId: Long,
        allowWaitlist: Boolean,
    ): ActivityResult<ActivityParticipation>

    suspend fun leaveActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityResult<Unit>
}
