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
        val unauthorized = UploadAvatarResult.Failure(UploadAvatarResult.Error.Unauthorized)
        return sessionManager.requestWithAccessToken<UploadAvatarResult>(unauthorized) { token ->
            repository.uploadAvatar(accessToken = token, photoUri = photoUri)
        }
    }
}
