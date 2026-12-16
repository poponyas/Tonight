package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import javax.inject.Inject

class DeleteAccountUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(): ProfileResult.Error? {
        val token = sessionManager.currentAccessToken() ?: return ProfileResult.Error.Unauthorized
        val error = repository.deleteAccount(token)
        if (error != null) return error
        return if (sessionManager.clearDeletedAccount() is SessionResult.Success) null
        else ProfileResult.Error.InvalidResponse
    }
}
