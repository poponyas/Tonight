package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.result.toProfileResultError
import java.util.UUID
import javax.inject.Inject

class GetOtherProfileUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(userId: UUID): ProfileResult<Profile> =
        sessionManager.requestWithAccessToken(ProfileResult.Error.Unauthorized, { it.toProfileResultError() }) { token ->
            repository.getOtherProfile(token, userId)
        }
}
