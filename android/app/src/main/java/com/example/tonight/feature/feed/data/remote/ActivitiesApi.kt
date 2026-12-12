package com.example.tonight.feature.feed.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface ActivitiesApi {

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
}
