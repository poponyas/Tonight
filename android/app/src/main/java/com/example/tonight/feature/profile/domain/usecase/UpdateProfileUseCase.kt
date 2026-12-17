package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import javax.inject.Inject

class UpdateProfileUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager
) {

    suspend operator fun invoke(
        displayName: String?,
        cityId: Long?,
        bio: String?,
        bioChanged: Boolean,
    ): ProfileResult {
        return sessionManager.requestWithAccessToken<ProfileResult>(ProfileResult.Error.Unauthorized) { token ->
            repository.patchProfile(token, displayName, cityId, bio, bioChanged)
        }
    }
}
