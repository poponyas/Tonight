package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.repository.RegistrationRepository
import javax.inject.Inject

class VerifyRegistrationCodeUseCase @Inject constructor(
    private val repository: RegistrationRepository
) {

    suspend operator fun invoke(token: String, code: String) =
        repository.verifyRegistrationCode(token, code)
}
