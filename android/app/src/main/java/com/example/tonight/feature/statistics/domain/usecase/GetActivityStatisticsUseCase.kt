package com.example.tonight.feature.statistics.domain.usecase

import com.example.tonight.feature.feed.domain.result.toActivityResultError
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.statistics.domain.model.AppStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatistics
import com.example.tonight.feature.statistics.domain.model.PersonalStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import com.example.tonight.feature.statistics.domain.model.WaitlistStatistics
import com.example.tonight.feature.statistics.domain.repository.ActivityStatisticsRepository
import java.time.YearMonth
import javax.inject.Inject

class GetActivityStatisticsUseCase @Inject constructor(
    private val repository: ActivityStatisticsRepository,
    private val session: SessionManager,
) {
    suspend fun personal(month: YearMonth): ActivityResult<PersonalStatistics> =
        session.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { token ->
            repository.getPersonal(token, month)
        }

    suspend fun categories(period: StatisticsPeriod, cityId: Long?): ActivityResult<CategoryStatistics> =
        session.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { token ->
            repository.getCategories(token, period, cityId)
        }

    suspend fun summary(period: StatisticsPeriod): ActivityResult<AppStatistics> =
        session.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { token ->
            repository.getSummary(token, period)
        }

    suspend fun waitlist(period: StatisticsPeriod, cityId: Long?): ActivityResult<WaitlistStatistics> =
        session.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { token ->
            repository.getWaitlist(token, period, cityId)
        }
}
