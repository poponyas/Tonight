package com.example.tonight.feature.feed.domain.usecase

import com.example.tonight.feature.feed.domain.result.toActivityResultError
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivityResult
import javax.inject.Inject

class JoinActivityUseCase @Inject constructor(
    private val repository: ActivitiesRepository,
    private val sessionManager: SessionManager,
) {

    suspend operator fun invoke(
        activityId: Long,
        allowWaitlist: Boolean,
    ): ActivityResult<ActivityParticipation> {
        return sessionManager.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { accessToken ->
            repository.joinActivity(accessToken, activityId, allowWaitlist)
        }
    }
}
