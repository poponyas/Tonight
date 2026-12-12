package com.example.tonight.feature.feed.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivityDetailsResult
import javax.inject.Inject

class GetActivityDetailsUseCase @Inject constructor(
    private val repository: ActivitiesRepository,
    private val sessionManager: SessionManager
) {

    suspend operator fun invoke(activityId: Long): ActivityDetailsResult {
        val accessToken = sessionManager.currentAccessToken()
            ?: return ActivityDetailsResult.Error.Unauthorized
        return repository.getActivity(accessToken, activityId)
    }
}
