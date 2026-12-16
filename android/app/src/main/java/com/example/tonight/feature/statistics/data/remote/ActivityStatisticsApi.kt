package com.example.tonight.feature.statistics.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

internal interface ActivityStatisticsApi {
    @GET("activities/me/statistics")
    suspend fun personal(
        @Header("Authorization") authorization: String,
        @Query("year") year: Int,
        @Query("month") month: Int,
    ): Response<PersonalStatisticsDto>

    @GET("activities/statistics/categories")
    suspend fun categories(
        @Header("Authorization") authorization: String,
        @Query("date_from") from: String,
        @Query("date_to") until: String,
        @Query("city_id") cityId: Long?,
    ): Response<CategoryStatisticsDto>
}

@Serializable
internal data class PersonalStatisticsDto(
    val year: Int,
    val month: Int,
    @SerialName("completed_count") val completedCount: Long,
    @SerialName("cancelled_count") val cancelledCount: Long,
    @SerialName("not_admitted_count") val notAdmittedCount: Long,
)

@Serializable
internal data class CategoryStatisticsDto(val items: List<CategoryStatisticsItemDto>)

@Serializable
internal data class CategoryStatisticsItemDto(
    @SerialName("city_id") val cityId: Long,
    @SerialName("city_name") val cityName: String,
    @SerialName("category_id") val categoryId: Long,
    @SerialName("category_name") val categoryName: String,
    @SerialName("activities_count") val activitiesCount: Long,
    @SerialName("total_capacity") val totalCapacity: Long,
    @SerialName("confirmed_count") val confirmedCount: Long,
    @SerialName("waitlisted_count") val waitlistedCount: Long,
    @SerialName("occupancy_percent") val occupancyPercent: Double,
    val rank: Long,
)
