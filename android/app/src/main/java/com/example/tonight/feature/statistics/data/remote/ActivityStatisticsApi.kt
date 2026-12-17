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

    @GET("admin/statistics")
    suspend fun summary(
        @Header("Authorization") authorization: String,
        @Query("date_from") from: String,
        @Query("date_to") until: String,
    ): Response<AppStatisticsDto>

    @GET("admin/statistics/waitlist")
    suspend fun waitlist(
        @Header("Authorization") authorization: String,
        @Query("date_from") from: String,
        @Query("date_to") until: String,
        @Query("city_id") cityId: Long?,
    ): Response<WaitlistStatisticsDto>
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

@Serializable
internal data class AppStatisticsDto(
    @SerialName("new_users_count") val newUsersCount: Long,
    @SerialName("deleted_users_count") val deletedUsersCount: Long,
    @SerialName("created_activities_count") val createdActivitiesCount: Long,
    @SerialName("completed_count") val completedCount: Long,
    @SerialName("cancelled_count") val cancelledCount: Long,
    @SerialName("planned_count") val plannedCount: Long,
    @SerialName("ongoing_count") val ongoingCount: Long,
)

@Serializable
internal data class WaitlistStatisticsDto(val items: List<WaitlistWeekDto>)

@Serializable
internal data class WaitlistWeekDto(
    @SerialName("week_start") val weekStart: String,
    @SerialName("waitlisted_count") val waitlistedCount: Long,
    @SerialName("promoted_count") val promotedCount: Long,
    @SerialName("cancelled_before_confirmation_count") val cancelledBeforeConfirmationCount: Long,
    @SerialName("still_waiting_count") val stillWaitingCount: Long,
    @SerialName("conversion_percent") val conversionPercent: Double?,
    @SerialName("avg_wait_seconds") val avgWaitSeconds: Double?,
    @SerialName("conversion_change_pp") val conversionChangePp: Double?,
)
