package com.example.tonight.feature.feed.data.repository

import com.example.tonight.feature.feed.data.remote.ActivitiesApi
import com.example.tonight.feature.feed.data.remote.ActivitiesPageResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityDetailsResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityParticipantResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityParticipantsPageResponseDto
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.result.ActivityResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response

class ActivitiesRepositoryImplTest {
    private var activities = ActivitiesPageResponseDto(emptyList(), 20, 0, false)
    private var participants = ActivityParticipantsPageResponseDto(emptyList(), 20, 0, false)
    private val participant = ActivityParticipantResponseDto(
        userId = "d18dee46-6eba-4960-bbe3-e86e940a4944",
        displayName = "Test participant",
        avatarUrl = null,
        avatarUrlExpiresAt = null,
    )

    private val repository = ActivitiesRepositoryImpl(object : ActivitiesApi {
        override suspend fun getActivities(
            authorization: String,
            cityId: Long?,
            categoryId: Long?,
            interestId: Long?,
            search: String?,
            sort: String?,
            startsFrom: String?,
            startsTo: String?,
            limit: Int?,
            offset: Int?,
        ) = Response.success(activities)

        override suspend fun getActivity(
            authorization: String,
            activityId: Long,
        ): Response<ActivityDetailsResponseDto> = error("Unexpected details request")

        override suspend fun getActivityParticipants(
            authorization: String,
            activityId: Long,
            limit: Int?,
            offset: Int?,
        ) = Response.success(participants)
    })

    @Test
    fun rejectsCatalogPageWithoutItemsWhenItClaimsMore() = runTest {
        activities = ActivitiesPageResponseDto(emptyList(), 20, 0, true)

        val result = repository.getActivities("test", ActivityCatalogQuery(cityId = 1), 2, 20, 0)

        assertEquals(ActivityResult.Error.InvalidResponse, result)
    }

    @Test
    fun rejectsParticipantPageWithWrongOffset() = runTest {
        participants = ActivityParticipantsPageResponseDto(listOf(participant), 20, 0, false)

        assertEquals(
            ActivityResult.Error.InvalidResponse,
            repository.getActivityParticipants("test", 42, limit = 20, offset = 20),
        )
    }

    @Test
    fun acceptsShortFinalParticipantPageAndPreservesOffset() = runTest {
        participants = ActivityParticipantsPageResponseDto(listOf(participant), 20, 20, false)

        val result = repository.getActivityParticipants("test", 42, limit = 20, offset = 20)
        check(result is ActivityResult.Success)
        assertEquals(20, result.data.offset)
        assertEquals(1, result.data.items.size)
        assertEquals(false, result.data.hasMore)
    }
}
