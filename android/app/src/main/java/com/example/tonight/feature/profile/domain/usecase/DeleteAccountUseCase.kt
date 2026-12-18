package com.example.tonight.feature.profile.domain.usecase

import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.result.toProfileResultError
import javax.inject.Inject

class DeleteAccountUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) {
    suspend operator fun invoke(): ProfileResult<Unit> {
        val result = sessionManager.requestWithAccessToken<ProfileResult<Unit>>(
            unauthorized = ProfileResult.Error.Unauthorized,
            onFailure = { it.toProfileResultError() },
            request = repository::deleteAccount,
        )
        if (result is ProfileResult.Error) return result
        return if (sessionManager.clearDeletedAccount() is SessionResult.Success) ProfileResult.Success(Unit)
        else ProfileResult.Error.Storage
    }
}
