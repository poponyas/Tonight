package com.example.tonight.feature.feed.data.repository

import com.example.tonight.feature.feed.data.mapper.toEntity
import com.example.tonight.feature.feed.data.remote.ActivitiesApi
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityPage
import com.example.tonight.feature.feed.domain.model.ActivityParticipantsPage
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivitiesResult
import com.example.tonight.feature.feed.domain.result.ActivityDetailsResult
import com.example.tonight.feature.feed.domain.result.ActivityParticipantsResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.time.format.DateTimeParseException
import javax.inject.Inject

class ActivitiesRepositoryImpl @Inject constructor(
    private val activitiesApi: ActivitiesApi
) : ActivitiesRepository {

    override suspend fun getActivities(
        accessToken: String,
        query: ActivityCatalogQuery,
        categoryId: Long,
        limit: Int,
        offset: Int
    ): ActivitiesResult {
        try {
            val response = activitiesApi.getActivities(
                authorization = "Bearer $accessToken",
                cityId = query.cityId,
                categoryId = categoryId,
                search = query.search,
                interestId = query.interestId,
                sort = query.sort,
                startsFrom = query.startsFrom,
                startsTo = query.startsTo,
                limit = limit,
                offset = offset
            )
            if (response.code() != 200) {
                return response.errorBody().use {
                    when (response.code()) {
                        400 -> ActivitiesResult.Error.InvalidRequest
                        401 -> ActivitiesResult.Error.Unauthorized
                        in 500..599 -> ActivitiesResult.Error.Server
                        else -> ActivitiesResult.Error.InvalidResponse
                    }
                }
            }
            val body = response.body() ?: return ActivitiesResult.Error.InvalidResponse
            return ActivitiesResult.Success(
                ActivityPage(
                    items = body.items.map { it.toEntity() },
                    limit = body.limit,
                    offset = body.offset,
                    hasMore = body.hasMore,
                )
            )
        } catch (_: IllegalArgumentException) {
            return ActivitiesResult.Error.InvalidResponse
        } catch (_: DateTimeParseException) {
            return ActivitiesResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            return ActivitiesResult.Error.Connection
        }
    }

    override suspend fun getActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityDetailsResult {
        return try {
            val response = activitiesApi.getActivity(
                authorization = "Bearer $accessToken",
                activityId = activityId,
            )
            if (response.code() != 200) {
                return response.errorBody().use {
                    when (response.code()) {
                        400 -> ActivityDetailsResult.Error.InvalidRequest
                        401 -> ActivityDetailsResult.Error.Unauthorized
                        404 -> ActivityDetailsResult.Error.NotFound
                        in 500..599 -> ActivityDetailsResult.Error.Server
                        else -> ActivityDetailsResult.Error.InvalidResponse
                    }
                }
            }

            val body = response.body() ?: return ActivityDetailsResult.Error.InvalidResponse
            ActivityDetailsResult.Success(body.toEntity())
        } catch (_: IllegalArgumentException) {
            ActivityDetailsResult.Error.InvalidResponse
        } catch (_: DateTimeParseException) {
            ActivityDetailsResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ActivityDetailsResult.Error.Connection
        }
    }

    override suspend fun getActivityParticipants(
        accessToken: String,
        activityId: Long,
        limit: Int,
        offset: Int,
    ): ActivityParticipantsResult {
        return try {
            val response = activitiesApi.getActivityParticipants(
                authorization = "Bearer $accessToken",
                activityId = activityId,
                limit = limit,
                offset = offset,
            )
            if (response.code() != 200) {
                return response.errorBody().use {
                    when (response.code()) {
                        400 -> ActivityParticipantsResult.Error.InvalidRequest
                        401 -> ActivityParticipantsResult.Error.Unauthorized
                        404 -> ActivityParticipantsResult.Error.NotFound
                        in 500..599 -> ActivityParticipantsResult.Error.Server
                        else -> ActivityParticipantsResult.Error.InvalidResponse
                    }
                }
            }

            val body = response.body() ?: return ActivityParticipantsResult.Error.InvalidResponse
            ActivityParticipantsResult.Success(
                ActivityParticipantsPage(
                    items = body.items.map { it.toEntity() },
                    limit = body.limit,
                    offset = body.offset,
                    hasMore = body.hasMore,
                )
            )
        } catch (_: IllegalArgumentException) {
            ActivityParticipantsResult.Error.InvalidResponse
        } catch (_: DateTimeParseException) {
            ActivityParticipantsResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ActivityParticipantsResult.Error.Connection
        }
    }
}
