package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.result.toProfileResultError
import javax.inject.Inject

class DeleteAvatarUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(): ProfileResult<Unit> {
        return sessionManager.requestWithAccessToken<ProfileResult<Unit>>(ProfileResult.Error.Unauthorized, { it.toProfileResultError() }) {
            repository.deleteAvatar(it)
        }
    }
}
