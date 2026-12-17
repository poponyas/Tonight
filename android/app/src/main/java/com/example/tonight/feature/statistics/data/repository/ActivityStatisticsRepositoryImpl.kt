package com.example.tonight.feature.statistics.data.repository

import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.statistics.data.remote.ActivityStatisticsApi
import com.example.tonight.feature.statistics.domain.model.AppStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatisticsItem
import com.example.tonight.feature.statistics.domain.model.PersonalStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import com.example.tonight.feature.statistics.domain.model.WaitlistStatistics
import com.example.tonight.feature.statistics.domain.model.WaitlistWeek
import com.example.tonight.feature.statistics.domain.repository.ActivityStatisticsRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import javax.inject.Inject

internal class ActivityStatisticsRepositoryImpl @Inject constructor(
    private val api: ActivityStatisticsApi,
) : ActivityStatisticsRepository {
    override suspend fun getPersonal(token: String, month: YearMonth): ActivityResult<PersonalStatistics> = request(
        call = { api.personal("Bearer $token", month.year, month.monthValue) },
        map = { dto ->
            require(dto.year == month.year && dto.month == month.monthValue)
            require(dto.completedCount >= 0 && dto.cancelledCount >= 0 && dto.notAdmittedCount >= 0)
            PersonalStatistics(dto.completedCount, dto.cancelledCount, dto.notAdmittedCount)
        },
    )

    override suspend fun getCategories(
        token: String,
        period: StatisticsPeriod,
        cityId: Long?,
    ): ActivityResult<CategoryStatistics> = request(
        call = { api.categories("Bearer $token", period.from.toString(), period.until.toString(), cityId) },
        map = { dto ->
            CategoryStatistics(dto.items.map { item ->
                require(item.cityId > 0 && item.categoryId > 0 && item.rank > 0)
                require(cityId == null || item.cityId == cityId)
                require(item.activitiesCount > 0 && item.totalCapacity > 0)
                require(item.confirmedCount >= 0 && item.waitlistedCount >= 0)
                require(item.occupancyPercent.isFinite() && item.occupancyPercent >= 0)
                CategoryStatisticsItem(
                    cityId = item.cityId,
                    cityName = item.cityName,
                    categoryId = item.categoryId,
                    categoryName = item.categoryName,
                    activitiesCount = item.activitiesCount,
                    totalCapacity = item.totalCapacity,
                    confirmedCount = item.confirmedCount,
                    waitlistedCount = item.waitlistedCount,
                    occupancyPercent = item.occupancyPercent,
                    rank = item.rank,
                )
            }.also { items ->
                require(items.distinctBy { it.cityId to it.categoryId }.size == items.size)
            })
        },
    )

    override suspend fun getSummary(token: String, period: StatisticsPeriod): ActivityResult<AppStatistics> = request(
        call = { api.summary("Bearer $token", period.from.toString(), period.until.toString()) },
        map = { dto ->
            AppStatistics(
                newUsersCount = dto.newUsersCount,
                deletedUsersCount = dto.deletedUsersCount,
                createdActivitiesCount = dto.createdActivitiesCount,
                completedCount = dto.completedCount,
                cancelledCount = dto.cancelledCount,
                plannedCount = dto.plannedCount,
                ongoingCount = dto.ongoingCount,
            )
        },
    )

    override suspend fun getWaitlist(
        token: String,
        period: StatisticsPeriod,
        cityId: Long?,
    ): ActivityResult<WaitlistStatistics> = request(
        call = { api.waitlist("Bearer $token", period.from.toString(), period.until.toString(), cityId) },
        map = { dto ->
            WaitlistStatistics(dto.items.map { week ->
                WaitlistWeek(
                    weekStart = LocalDate.parse(week.weekStart),
                    waitlistedCount = week.waitlistedCount,
                    promotedCount = week.promotedCount,
                    cancelledBeforeConfirmationCount = week.cancelledBeforeConfirmationCount,
                    stillWaitingCount = week.stillWaitingCount,
                    conversionPercent = week.conversionPercent,
                    avgWaitSeconds = week.avgWaitSeconds,
                    conversionChangePp = week.conversionChangePp,
                )
            })
        },
    )

    private suspend fun <T : Any, R> request(
        call: suspend () -> Response<T>,
        map: (T) -> R,
    ): ActivityResult<R> = try {
        val response = call()
        if (response.code() == 200) {
            ActivityResult.Success(map(requireNotNull(response.body())))
        } else {
            response.errorBody()?.close()
            when (response.code()) {
                400 -> ActivityResult.Error.InvalidRequest
                401 -> ActivityResult.Error.Unauthorized
                403 -> ActivityResult.Error.ActivityForbidden
                422 -> ActivityResult.Error.InvalidCity
                in 500..599 -> ActivityResult.Error.Server
                else -> ActivityResult.Error.InvalidResponse
            }
        }
    } catch (_: DateTimeParseException) {
        ActivityResult.Error.InvalidResponse
    } catch (_: IllegalArgumentException) {
        ActivityResult.Error.InvalidResponse
    } catch (_: IOException) {
        currentCoroutineContext().ensureActive()
        ActivityResult.Error.Connection
    }
}
