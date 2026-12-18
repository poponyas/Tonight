package com.example.tonight.feature.feed.domain.usecase

import com.example.tonight.feature.feed.domain.result.toActivityResultError
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivityResult
import javax.inject.Inject

class GetRecommendationsUseCase @Inject constructor(
    private val repository: ActivitiesRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke() = sessionManager.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { token ->
        repository.getRecommendations(token)
    }
}
