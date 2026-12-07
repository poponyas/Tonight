package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.repository.SessionRepository
import com.example.tonight.feature.auth.domain.session.SessionManager
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val repository: SessionRepository,
    private val session: SessionManager,
) {
    suspend operator fun invoke(email: String, password: String): SessionResult<Unit> = when (
        val result = repository.login(email, password)
    ) {
        is SessionResult.Success -> session.establish(result.value)
        is SessionResult.Error -> result
    }
}
