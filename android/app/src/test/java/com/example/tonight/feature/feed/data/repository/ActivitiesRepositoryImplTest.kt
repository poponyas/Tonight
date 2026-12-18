package com.example.tonight.feature.feed.data.repository

import com.example.tonight.di.NetworkModule
import com.example.tonight.feature.feed.data.remote.ActivitiesApi
import com.example.tonight.feature.feed.data.remote.ActivitiesPageResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityDetailsResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityIdResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityParticipantResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityParticipantsPageResponseDto
import com.example.tonight.feature.feed.data.remote.ActivityRegistrationResponseDto
import com.example.tonight.feature.feed.data.remote.CreateActivityRequestDto
import com.example.tonight.feature.feed.data.remote.JoinActivityRequestDto
import com.example.tonight.feature.feed.data.remote.RecommendedActivitiesResponseDto
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityPatch
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import com.example.tonight.feature.feed.domain.model.MyActivitiesScope
import com.example.tonight.feature.feed.domain.model.NewActivity
import com.example.tonight.feature.feed.domain.result.ActivityResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response as HttpResponse
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import java.time.OffsetDateTime

class ActivitiesRepositoryImplTest {
    private var activities = ActivitiesPageResponseDto(emptyList(), 20, 0, false)
    private var myActivities = ActivitiesPageResponseDto(emptyList(), 20, 20, false)
    private var sentScope: String? = null
    private var participants = ActivityParticipantsPageResponseDto(emptyList(), 20, 0, false)
    private lateinit var registration: Response<ActivityRegistrationResponseDto>
    private lateinit var activityCreated: Response<ActivityIdResponseDto>
    private lateinit var activityCancelled: Response<Unit>
    private lateinit var activityUpdated: Response<ActivityIdResponseDto>
    private lateinit var sentPatch: JsonObject
    private lateinit var sentActivity: CreateActivityRequestDto
    private var allowWaitlistSent: Boolean? = null
    private val participant = ActivityParticipantResponseDto(
        userId = "d18dee46-6eba-4960-bbe3-e86e940a4944",
        displayName = "Test participant",
        avatarUrl = null,
        avatarUrlExpiresAt = null,
    )

    private val repository = ActivitiesRepositoryImpl(object : ActivitiesApi {
        override suspend fun cancelActivity(authorization: String, activityId: Long): Response<Unit> {
            assertEquals("Bearer test", authorization)
            assertEquals(42L, activityId)
            return activityCancelled
        }

        override suspend fun updateActivity(
            authorization: String,
            activityId: Long,
            request: JsonObject,
        ): Response<ActivityIdResponseDto> {
            assertEquals("Bearer test", authorization)
            assertEquals(42L, activityId)
            sentPatch = request
            return activityUpdated
        }

        override suspend fun createActivity(
            authorization: String,
            request: CreateActivityRequestDto,
        ): Response<ActivityIdResponseDto> {
            assertEquals("Bearer test", authorization)
            sentActivity = request
            return activityCreated
        }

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

        override suspend fun getRecommendations(authorization: String): Response<RecommendedActivitiesResponseDto> = error("Unexpected recommendations request")

        override suspend fun getMyActivities(
            authorization: String,
            scope: String,
            limit: Int,
            offset: Int,
        ): Response<ActivitiesPageResponseDto> {
            assertEquals("Bearer test", authorization)
            assertEquals(20, limit)
            assertEquals(20, offset)
            sentScope = scope
            return Response.success(myActivities)
        }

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

        override suspend fun joinActivity(
            authorization: String,
            activityId: Long,
            request: JoinActivityRequestDto,
        ): Response<ActivityRegistrationResponseDto> {
            assertEquals("Bearer test", authorization)
            assertEquals(42L, activityId)
            allowWaitlistSent = request.allowWaitlist
            return registration
        }

        override suspend fun leaveActivity(
            authorization: String,
            activityId: Long,
        ): Response<Unit> {
            assertEquals("Bearer test", authorization)
            assertEquals(42L, activityId)
            return Response.success<Unit>(204, null)
        }
    })

    @Test
    fun cancellationAcceptsTheEmptySuccessResponse() = runTest {
        activityCancelled = Response.success<Unit>(204, null)
        assertEquals(ActivityResult.Success(Unit), repository.cancelActivity("test", 42))
    }

    @Test
    fun cancellationSendsDeleteToTheActivityWithoutABody() = runTest {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("DELETE", request.method)
            assertEquals("/api/v1/activities/42", request.url.encodedPath)
            assertEquals("Bearer test", request.header("Authorization"))
            assertEquals(null, request.body)
            HttpResponse.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(204)
                .message("No Content")
                .body("".toResponseBody())
                .build()
        }.build()
        val api = NetworkModule.provideRetrofit().newBuilder()
            .baseUrl("http://localhost/api/v1/")
            .client(client)
            .build()
            .create(ActivitiesApi::class.java)

        assertEquals(204, api.cancelActivity("Bearer test", 42).code())
    }

    @Test
    fun cancellationPreservesServerRefusals() = runTest {
        activityCancelled = Response.error(
            409,
            """{"error":"activity_started","message":"Activity has already started"}""".toResponseBody(),
        )
        assertEquals(ActivityResult.Error.ActivityStarted, repository.cancelActivity("test", 42))

        activityCancelled = Response.error(
            403,
            """{"error":"activity_forbidden","message":"Only the organizer can change this activity"}""".toResponseBody(),
        )
        assertEquals(ActivityResult.Error.ActivityForbidden, repository.cancelActivity("test", 42))
    }

    @Test
    fun createsWithRfc3339StartAndLetsServerSetTheEnd() = runTest {
        activityCreated = Response.success(201, ActivityIdResponseDto(42))
        val activity = NewActivity(
            title = "Board games",
            description = null,
            cityId = 14,
            categoryId = 2,
            interestIds = emptyList(),
            locationText = "Park",
            startsAt = OffsetDateTime.parse("2030-01-02T18:00:00+03:00"),
            endsAt = null,
            capacity = 1,
        )

        assertEquals(ActivityResult.Success(42L), repository.createActivity("test", activity))
        val body = Json.encodeToJsonElement(sentActivity).jsonObject
        assertEquals("2030-01-02T15:00:00Z", body["starts_at"]?.jsonPrimitive?.content)
        assertEquals("14", body["city_id"]?.jsonPrimitive?.content)
        assertEquals("1", body["capacity"]?.jsonPrimitive?.content)
        assertEquals(false, "ends_at" in body)
        assertEquals(false, "interest_ids" in body)
        assertEquals(false, "description" in body)

        assertEquals(
            ActivityResult.Success(42L),
            repository.createActivity("test", activity.copy(endsAt = activity.startsAt.plusHours(3))),
        )
        val explicitEnd = Json.encodeToJsonElement(sentActivity).jsonObject["ends_at"]
        assertEquals("2030-01-02T18:00:00Z", explicitEnd?.jsonPrimitive?.content)
    }

    @Test
    fun patchIncludesExplicitNullAndAnEmptyInterestListOnlyWhenRequested() = runTest {
        activityUpdated = Response.success(ActivityIdResponseDto(42))
        val patch = ActivityPatch(description = ActivityPatch.NullableChange(null), interestIds = emptyList())
        assertEquals(ActivityResult.Success(Unit), repository.updateActivity("test", 42, patch))
        assertEquals("""{"description":null,"interest_ids":[]}""", sentPatch.toString())

        assertEquals(ActivityResult.Success(Unit), repository.updateActivity("test", 42, ActivityPatch(title = "Park")))
        assertEquals("""{"title":"Park"}""", sentPatch.toString())
    }

    @Test
    fun patchDistinguishesTheConflictWithParticipants() = runTest {
        activityUpdated = Response.error(
            409,
            """{"error":"activity_has_participants","message":"Activity has participants"}""".toResponseBody(),
        )
        assertEquals(
            ActivityResult.Error.ActivityHasParticipants,
            repository.updateActivity("test", 42, ActivityPatch(title = "Park")),
        )
    }

    @Test
    fun rejectsCatalogPageWithoutItemsWhenItClaimsMore() = runTest {
        activities = ActivitiesPageResponseDto(emptyList(), 20, 0, true)

        val result = repository.getActivities("test", ActivityCatalogQuery(cityId = 1), 2, 20, 0)

        assertEquals(ActivityResult.Error.InvalidResponse, result)
    }

    @Test
    fun sendsAllPersonalScopesAndAcceptsAnEmptyFinalPage() = runTest {
        val scopes = mapOf(
            MyActivitiesScope.Confirmed to "confirmed",
            MyActivitiesScope.Organized to "organized",
            MyActivitiesScope.Waitlisted to "waitlisted",
            MyActivitiesScope.History to "history",
        )
        for ((scope, expected) in scopes) {
            val result = repository.getMyActivities("test", scope, limit = 20, offset = 20)
            check(result is ActivityResult.Success)
            assertEquals(expected, sentScope)
            assertEquals(20, result.data.offset)
            assertEquals(false, result.data.hasMore)
            assertEquals(0, result.data.items.size)
        }
    }

    @Test
    fun rejectsPersonalPageWithWrongOffset() = runTest {
        myActivities = ActivitiesPageResponseDto(emptyList(), 20, 0, false)
        val result = repository.getMyActivities("test", MyActivitiesScope.History, limit = 20, offset = 20)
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

    @Test
    fun requiresExplicitConsentOnlyForWaitlistRequiredConflict() = runTest {
        registration = Response.error(
            409,
            """{"error":"waitlist_required","message":"Consent required"}""".toResponseBody(),
        )
        assertEquals(
            ActivityResult.Error.WaitlistRequired,
            repository.joinActivity("test", 42, allowWaitlist = false),
        )
        assertEquals(false, allowWaitlistSent)

        registration = Response.error(
            409,
            """{"error":"already_registered","message":"Already registered"}""".toResponseBody(),
        )
        assertEquals(
            ActivityResult.Error.AlreadyRegistered,
            repository.joinActivity("test", 42, allowWaitlist = false),
        )
    }

    @Test
    fun preservesIndividualParticipationConflicts() = runTest {
        val conflicts = mapOf(
            "schedule_conflict" to ActivityResult.Error.ScheduleConflict,
            "already_registered" to ActivityResult.Error.AlreadyRegistered,
            "activity_started" to ActivityResult.Error.ActivityStarted,
            "activity_cancelled" to ActivityResult.Error.ActivityCancelled,
            "future_error" to ActivityResult.Error.Conflict,
        )
        for ((code, expected) in conflicts) {
            registration = Response.error(409, """{"error":"$code","message":"Conflict"}""".toResponseBody())
            assertEquals(expected, repository.joinActivity("test", 42, allowWaitlist = false))
        }
    }

    @Test
    fun mapsActualJoinStateAfterWaitlistConsent() = runTest {
        registration = Response.success(201, ActivityRegistrationResponseDto("confirmed"))
        assertEquals(
            ActivityResult.Success(ActivityParticipation.Confirmed),
            repository.joinActivity("test", 42, allowWaitlist = true),
        )
        assertEquals(true, allowWaitlistSent)

        registration = Response.success(201, ActivityRegistrationResponseDto("waitlisted"))
        assertEquals(
            ActivityResult.Success(ActivityParticipation.Waitlisted),
            repository.joinActivity("test", 42, allowWaitlist = true),
        )
    }

    @Test
    fun acceptsLeaveWithEmptyBody() = runTest {
        assertEquals(ActivityResult.Success(Unit), repository.leaveActivity("test", 42))
    }
}
