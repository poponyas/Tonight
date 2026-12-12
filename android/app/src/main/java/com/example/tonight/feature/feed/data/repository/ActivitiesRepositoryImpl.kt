package com.example.tonight.feature.feed.data.repository

import com.example.tonight.feature.feed.data.mapper.toEntity
import com.example.tonight.feature.feed.data.remote.ActivitiesApi
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityPage
import com.example.tonight.feature.feed.domain.model.ActivityParticipantsPage
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivityResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import retrofit2.Response
import java.io.IOException
import java.time.format.DateTimeParseException
import javax.inject.Inject

class ActivitiesRepositoryImpl @Inject constructor(
    private val activitiesApi: ActivitiesApi,
) : ActivitiesRepository {

    override suspend fun getActivities(
        accessToken: String,
        query: ActivityCatalogQuery,
        categoryId: Long,
        limit: Int,
        offset: Int,
    ): ActivityResult<ActivityPage> = activityRequest(
        call = {
            activitiesApi.getActivities(
                authorization = "Bearer $accessToken",
                cityId = query.cityId,
                categoryId = categoryId,
                search = query.search,
                interestId = query.interestId,
                sort = query.sort,
                startsFrom = query.startsFrom,
                startsTo = query.startsTo,
                limit = limit,
                offset = offset,
            )
        },
        map = { body ->
            validatePage(limit, offset, body.limit, body.offset, body.items.size, body.hasMore)
            ActivityPage(
                items = body.items.map { it.toEntity() },
                limit = body.limit,
                offset = body.offset,
                hasMore = body.hasMore,
            )
        },
    )

    override suspend fun getActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityResult<ActivityDetails> = activityRequest(
        call = {
            activitiesApi.getActivity(
                authorization = "Bearer $accessToken",
                activityId = activityId,
            )
        },
        map = { it.toEntity() },
    )

    override suspend fun getActivityParticipants(
        accessToken: String,
        activityId: Long,
        limit: Int,
        offset: Int,
    ): ActivityResult<ActivityParticipantsPage> = activityRequest(
        call = {
            activitiesApi.getActivityParticipants(
                authorization = "Bearer $accessToken",
                activityId = activityId,
                limit = limit,
                offset = offset,
            )
        },
        map = { body ->
            validatePage(limit, offset, body.limit, body.offset, body.items.size, body.hasMore)
            ActivityParticipantsPage(
                items = body.items.map { it.toEntity() },
                limit = body.limit,
                offset = body.offset,
                hasMore = body.hasMore,
            )
        },
    )

    private fun validatePage(
        requestedLimit: Int,
        requestedOffset: Int,
        limit: Int,
        offset: Int,
        itemCount: Int,
        hasMore: Boolean,
    ) {
        require(limit == requestedLimit && offset == requestedOffset)
        require(itemCount <= limit)
        require(!hasMore || (itemCount == limit && offset <= Int.MAX_VALUE - limit))
    }

    private suspend fun <T : Any, R> activityRequest(
        call: suspend () -> Response<T>,
        map: (T) -> R,
    ): ActivityResult<R> {
        return try {
            val response = call()

            if (response.code() != 200) {
                response.errorBody()?.close()

                return when (response.code()) {
                    400 -> ActivityResult.Error.InvalidRequest
                    401 -> ActivityResult.Error.Unauthorized
                    404 -> ActivityResult.Error.NotFound
                    in 500..599 -> ActivityResult.Error.Server
                    else -> ActivityResult.Error.InvalidResponse
                }
            }

            val body = response.body()
                ?: return ActivityResult.Error.InvalidResponse

            ActivityResult.Success(map(body))

        } catch (_: IllegalArgumentException) {
            ActivityResult.Error.InvalidResponse
        } catch (_: DateTimeParseException) {
            ActivityResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ActivityResult.Error.Connection
        }
    }
}
