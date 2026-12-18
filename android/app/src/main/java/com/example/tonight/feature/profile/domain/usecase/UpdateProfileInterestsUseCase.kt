package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.result.toProfileResultError
import javax.inject.Inject

class UpdateProfileInterestsUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(interestIds: List<Long>): ProfileResult<List<Interest>> {
        return sessionManager.requestWithAccessToken<ProfileResult<List<Interest>>>(
            unauthorized = ProfileResult.Error.Unauthorized,
            onFailure = { it.toProfileResultError() },
        ) { token -> repository.updateProfileInterests(token, interestIds) }
    }
}
