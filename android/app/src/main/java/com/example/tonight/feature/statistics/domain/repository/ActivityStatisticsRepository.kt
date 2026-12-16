package com.example.tonight.feature.statistics.domain.repository

import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.statistics.domain.model.CategoryStatistics
import com.example.tonight.feature.statistics.domain.model.PersonalStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import java.time.YearMonth

internal interface ActivityStatisticsRepository {
    suspend fun getPersonal(token: String, month: YearMonth): ActivityResult<PersonalStatistics>

    suspend fun getCategories(
        token: String,
        period: StatisticsPeriod,
        cityId: Long?,
    ): ActivityResult<CategoryStatistics>
}
