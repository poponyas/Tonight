package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import javax.inject.Inject

class GetProfileUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager
) {

    suspend operator fun invoke(): ProfileResult {
        return sessionManager.requestWithAccessToken(ProfileResult.Error.Unauthorized) { accessToken ->
            repository.getProfile(accessToken)
        }
    }
}
