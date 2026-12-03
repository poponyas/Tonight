package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.result.CompleteRegistrationResult
import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.repository.RegistrationRepository
import com.example.tonight.feature.auth.domain.session.SessionManager
import javax.inject.Inject

class CompleteRegistrationUseCase @Inject constructor(
    private val repository: RegistrationRepository,
    private val session: SessionManager,
) {
    suspend operator fun invoke(
        token: String,
        displayName: String,
        cityId: Long,
        interestIds: Set<Long>,
    ): CompleteRegistrationResult<Unit> = when (
        val result = repository.completeRegistration(token, displayName.trim(), cityId, interestIds.sorted())
    ) {
        is CompleteRegistrationResult.Error -> result
        is CompleteRegistrationResult.Success -> when (session.establish(result.value)) {
            is SessionResult.Success -> CompleteRegistrationResult.Success(Unit)
            is SessionResult.Error -> CompleteRegistrationResult.Error.Storage
        }
    }
}
