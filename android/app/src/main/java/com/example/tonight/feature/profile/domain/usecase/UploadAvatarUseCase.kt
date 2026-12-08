package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.UploadAvatarResult
import javax.inject.Inject

class UploadAvatarUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(photoUri: String): UploadAvatarResult {
        val accessToken = sessionManager.currentAccessToken()
            ?: return UploadAvatarResult.Failure(UploadAvatarResult.Error.Unauthorized)

        return repository.uploadAvatar(accessToken = accessToken, photoUri = photoUri)
    }
}
