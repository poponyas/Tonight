package com.example.tonight.feature.feed.domain.usecase

import com.example.tonight.feature.feed.domain.result.toActivityResultError
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityPage
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivityResult
import javax.inject.Inject

class GetActivitiesUseCase @Inject constructor(
    private val activitiesRepository: ActivitiesRepository,
    private val sessionManager: SessionManager
) {

    suspend operator fun invoke(
        query: ActivityCatalogQuery,
        categoryId: Long,
        limit: Int,
        offset: Int,
    ): ActivityResult<ActivityPage> {
        return sessionManager.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { accessToken ->
            activitiesRepository.getActivities(accessToken, query, categoryId, limit, offset)
        }
    }
}
