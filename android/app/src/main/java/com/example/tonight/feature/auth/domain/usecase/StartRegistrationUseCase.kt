package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.repository.RegistrationRepository
import javax.inject.Inject

class StartRegistrationUseCase @Inject constructor(
    private val repository: RegistrationRepository
) {

    suspend operator fun invoke(email: String, password: String) =
        repository.startRegistration(email, password)
}
