package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.result.UpdateProfileInterestsResult
import javax.inject.Inject

class UpdateProfileInterestsUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(interestIds: List<Long>): UpdateProfileInterestsResult {
        val accessToken = sessionManager.currentAccessToken()
            ?: return UpdateProfileInterestsResult.Failure(ProfileResult.Error.Unauthorized)

        return repository.updateProfileInterests(accessToken, interestIds)
    }
}
