package com.example.tonight.feature.statistics.domain.repository

import com.example.tonight.feature.statistics.domain.model.AppStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatistics
import com.example.tonight.feature.statistics.domain.model.PersonalStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import com.example.tonight.feature.statistics.domain.model.WaitlistStatistics
import com.example.tonight.feature.statistics.domain.result.StatisticsResult
import java.time.YearMonth

interface ActivityStatisticsRepository {
    suspend fun getPersonal(token: String, month: YearMonth): StatisticsResult<PersonalStatistics>

    suspend fun getCategories(
        token: String,
        period: StatisticsPeriod,
        cityId: Long?,
    ): StatisticsResult<CategoryStatistics>

    suspend fun getSummary(token: String, period: StatisticsPeriod): StatisticsResult<AppStatistics>

    suspend fun getWaitlist(token: String, period: StatisticsPeriod, cityId: Long?): StatisticsResult<WaitlistStatistics>
}
