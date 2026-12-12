package com.example.tonight.feature.feed.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivitiesResult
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
    ): ActivitiesResult {
        val accessToken = sessionManager.currentAccessToken()
            ?: return ActivitiesResult.Error.Unauthorized
        return activitiesRepository.getActivities(accessToken, query, categoryId, limit, offset)
    }
}
