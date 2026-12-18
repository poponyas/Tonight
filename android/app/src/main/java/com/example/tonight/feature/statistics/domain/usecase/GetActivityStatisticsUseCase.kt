package com.example.tonight.feature.statistics.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.statistics.domain.model.AppStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatistics
import com.example.tonight.feature.statistics.domain.model.PersonalStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import com.example.tonight.feature.statistics.domain.model.WaitlistStatistics
import com.example.tonight.feature.statistics.domain.repository.ActivityStatisticsRepository
import com.example.tonight.feature.statistics.domain.result.StatisticsResult
import com.example.tonight.feature.statistics.domain.result.toStatisticsResultError
import java.time.YearMonth
import javax.inject.Inject

class GetActivityStatisticsUseCase @Inject constructor(
    private val repository: ActivityStatisticsRepository,
    private val session: SessionManager,
) {
    suspend fun personal(month: YearMonth): StatisticsResult<PersonalStatistics> =
        session.requestWithAccessToken(StatisticsResult.Error.Unauthorized, { it.toStatisticsResultError() }) { token ->
            repository.getPersonal(token, month)
        }

    suspend fun categories(period: StatisticsPeriod, cityId: Long?): StatisticsResult<CategoryStatistics> =
        session.requestWithAccessToken(StatisticsResult.Error.Unauthorized, { it.toStatisticsResultError() }) { token ->
            repository.getCategories(token, period, cityId)
        }

    suspend fun summary(period: StatisticsPeriod): StatisticsResult<AppStatistics> =
        session.requestWithAccessToken(StatisticsResult.Error.Unauthorized, { it.toStatisticsResultError() }) { token ->
            repository.getSummary(token, period)
        }

    suspend fun waitlist(period: StatisticsPeriod, cityId: Long?): StatisticsResult<WaitlistStatistics> =
        session.requestWithAccessToken(StatisticsResult.Error.Unauthorized, { it.toStatisticsResultError() }) { token ->
            repository.getWaitlist(token, period, cityId)
        }
}
