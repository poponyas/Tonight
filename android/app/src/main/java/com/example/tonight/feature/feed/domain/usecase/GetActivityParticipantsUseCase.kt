package com.example.tonight.feature.feed.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivityParticipantsResult
import javax.inject.Inject

class GetActivityParticipantsUseCase @Inject constructor(
    private val repository: ActivitiesRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(
        activityId: Long,
        limit: Int,
        offset: Int,
    ): ActivityParticipantsResult {
        val accessToken = sessionManager.currentAccessToken()
            ?: return ActivityParticipantsResult.Error.Unauthorized
        return repository.getActivityParticipants(accessToken, activityId, limit, offset)
    }
}
