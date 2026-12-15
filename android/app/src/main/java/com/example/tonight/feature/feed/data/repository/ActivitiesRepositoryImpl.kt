package com.example.tonight.feature.feed.data.repository

import com.example.tonight.core.network.parseErrorCode
import com.example.tonight.feature.feed.data.mapper.toActivityParticipation
import com.example.tonight.feature.feed.data.mapper.toEntity
import com.example.tonight.feature.feed.data.mapper.toJson
import com.example.tonight.feature.feed.data.remote.ActivitiesApi
import com.example.tonight.feature.feed.data.remote.ActivitiesPageResponseDto
import com.example.tonight.feature.feed.data.remote.CreateActivityRequestDto
import com.example.tonight.feature.feed.data.remote.JoinActivityRequestDto
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.feature.feed.domain.model.ActivityPage
import com.example.tonight.feature.feed.domain.model.ActivityParticipantsPage
import com.example.tonight.feature.feed.domain.model.ActivityPatch
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import com.example.tonight.feature.feed.domain.model.MyActivitiesScope
import com.example.tonight.feature.feed.domain.model.NewActivity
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

    override suspend fun cancelActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityResult<Unit> = activityRequest(
        successCode = 204,
        call = {
            activitiesApi.cancelActivity(
                authorization = "Bearer $accessToken",
                activityId = activityId,
            )
        },
        map = {},
    )

    override suspend fun updateActivity(
        accessToken: String,
        activityId: Long,
        patch: ActivityPatch,
    ): ActivityResult<Unit> = activityRequest(
        call = {
            activitiesApi.updateActivity(
                authorization = "Bearer $accessToken",
                activityId = activityId,
                request = patch.toJson(),
            )
        },
        map = { require(it.body()?.id == activityId) },
    )

    override suspend fun createActivity(
        accessToken: String,
        activity: NewActivity,
    ): ActivityResult<Long> = activityRequest(
        successCode = 201,
        call = {
            activitiesApi.createActivity(
                authorization = "Bearer $accessToken",
                request = CreateActivityRequestDto(
                    title = activity.title,
                    description = activity.description,
                    cityId = activity.cityId,
                    categoryId = activity.categoryId,
                    interestIds = activity.interestIds,
                    locationText = activity.locationText,
                    startsAt = activity.startsAt.toInstant().toString(),
                    endsAt = activity.endsAt?.toInstant()?.toString(),
                    capacity = activity.capacity,
                ),
            )
        },
        map = { requireNotNull(it.body()).id.also { id -> require(id > 0) } },
    )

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
        map = { requireNotNull(it.body()).toPage(limit, offset) },
    )

    override suspend fun getRecommendations(accessToken: String): ActivityResult<List<ActivityListItem>> = activityRequest(
        call = { activitiesApi.getRecommendations("Bearer $accessToken") },
        map = { requireNotNull(it.body()).items.map { item -> item.toEntity() } },
    )

    override suspend fun getMyActivities(
        accessToken: String,
        scope: MyActivitiesScope,
        limit: Int,
        offset: Int,
    ): ActivityResult<ActivityPage> = activityRequest(
        call = {
            activitiesApi.getMyActivities(
                authorization = "Bearer $accessToken",
                scope = when (scope) {
                    MyActivitiesScope.Confirmed -> "confirmed"
                    MyActivitiesScope.Organized -> "organized"
                    MyActivitiesScope.Waitlisted -> "waitlisted"
                    MyActivitiesScope.History -> "history"
                },
                limit = limit,
                offset = offset,
            )
        },
        map = { requireNotNull(it.body()).toPage(limit, offset) },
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
        map = { requireNotNull(it.body()).toEntity() },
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
        map = { response ->
            val body = requireNotNull(response.body())
            validatePage(limit, offset, body.limit, body.offset, body.items.size, body.hasMore)
            ActivityParticipantsPage(
                items = body.items.map { it.toEntity() },
                limit = body.limit,
                offset = body.offset,
                hasMore = body.hasMore,
            )
        },
    )

    override suspend fun joinActivity(
        accessToken: String,
        activityId: Long,
        allowWaitlist: Boolean,
    ): ActivityResult<ActivityParticipation> = activityRequest(
        successCode = 201,
        call = {
            activitiesApi.joinActivity(
                authorization = "Bearer $accessToken",
                activityId = activityId,
                request = JoinActivityRequestDto(allowWaitlist),
            )
        },
        map = { requireNotNull(it.body()).state.toActivityParticipation() },
    )

    override suspend fun leaveActivity(
        accessToken: String,
        activityId: Long,
    ): ActivityResult<Unit> = activityRequest(
        successCode = 204,
        call = {
            activitiesApi.leaveActivity(
                authorization = "Bearer $accessToken",
                activityId = activityId,
            )
        },
        map = {},
    )

    private fun ActivitiesPageResponseDto.toPage(requestedLimit: Int, requestedOffset: Int): ActivityPage {
        validatePage(requestedLimit, requestedOffset, limit, offset, items.size, hasMore)
        return ActivityPage(
            items = items.map { it.toEntity() },
            limit = limit,
            offset = offset,
            hasMore = hasMore,
        )
    }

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
        successCode: Int = 200,
        call: suspend () -> Response<T>,
        map: (Response<T>) -> R,
    ): ActivityResult<R> {
        return try {
            val response = call()

            if (response.code() != successCode) {
                return response.errorBody().use { body ->
                    when (response.code()) {
                        400 -> ActivityResult.Error.InvalidRequest
                        401 -> ActivityResult.Error.Unauthorized
                        403 -> ActivityResult.Error.ActivityForbidden
                        404 -> ActivityResult.Error.NotFound
                        409 -> when (parseErrorCode(body?.string())) {
                            "waitlist_required" -> ActivityResult.Error.WaitlistRequired
                            "schedule_conflict" -> ActivityResult.Error.ScheduleConflict
                            "already_registered" -> ActivityResult.Error.AlreadyRegistered
                            "activity_started" -> ActivityResult.Error.ActivityStarted
                            "activity_cancelled" -> ActivityResult.Error.ActivityCancelled
                            "activity_has_participants" -> ActivityResult.Error.ActivityHasParticipants
                            else -> ActivityResult.Error.Conflict
                        }
                        422 -> when (parseErrorCode(body?.string())) {
                            "invalid_category" -> ActivityResult.Error.InvalidCategory
                            "invalid_city" -> ActivityResult.Error.InvalidCity
                            "invalid_interests" -> ActivityResult.Error.InvalidInterests
                            "invalid_starts_at" -> ActivityResult.Error.InvalidStartsAt
                            "invalid_ends_at" -> ActivityResult.Error.InvalidEndsAt
                            else -> ActivityResult.Error.InvalidInput
                        }
                        in 500..599 -> ActivityResult.Error.Server
                        else -> ActivityResult.Error.InvalidResponse
                    }
                }
            }

            ActivityResult.Success(map(response))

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
