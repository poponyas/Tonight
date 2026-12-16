package com.example.tonight.feature.feed.data.remote

import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ActivitiesApi {

    @DELETE("activities/{activity_id}")
    suspend fun cancelActivity(
        @Header("Authorization") authorization: String,
        @Path("activity_id") activityId: Long,
    ): Response<Unit>

    @PATCH("activities/{activity_id}")
    suspend fun updateActivity(
        @Header("Authorization") authorization: String,
        @Path("activity_id") activityId: Long,
        @Body request: JsonObject,
    ): Response<ActivityIdResponseDto>

    @POST("activities")
    suspend fun createActivity(
        @Header("Authorization") authorization: String,
        @Body request: CreateActivityRequestDto,
    ): Response<ActivityIdResponseDto>

    @GET("activities")
    suspend fun getActivities(
        @Header("Authorization") authorization: String,
        @Query("city_id") cityId: Long? = null,
        @Query("category_id") categoryId: Long? = null,
        @Query("interest_id") interestId: Long? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = null,
        @Query("starts_from") startsFrom: String? = null,
        @Query("starts_to") startsTo: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<ActivitiesPageResponseDto>

    @GET("activities/recommended")
    suspend fun getRecommendations(
        @Header("Authorization") authorization: String
    ): Response<RecommendedActivitiesResponseDto>

    @GET("activities/me")
    suspend fun getMyActivities(
        @Header("Authorization") authorization: String,
        @Query("scope") scope: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<ActivitiesPageResponseDto>

    @GET("activities/{activity_id}")
    suspend fun getActivity(
        @Header("Authorization") authorization: String,
        @Path("activity_id") activityId: Long
    ): Response<ActivityDetailsResponseDto>

    @GET("activities/{activity_id}/participants")
    suspend fun getActivityParticipants(
        @Header("Authorization") authorization: String,
        @Path("activity_id") activityId: Long,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
    ): Response<ActivityParticipantsPageResponseDto>

    @POST("activities/{activity_id}/registrations")
    suspend fun joinActivity(
        @Header("Authorization") authorization: String,
        @Path("activity_id") activityId: Long,
        @Body request: JoinActivityRequestDto,
    ): Response<ActivityRegistrationResponseDto>

    @DELETE("activities/{activity_id}/registrations/me")
    suspend fun leaveActivity(
        @Header("Authorization") authorization: String,
        @Path("activity_id") activityId: Long,
    ): Response<Unit>
}
