package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.repository.PasswordResetRepository
import javax.inject.Inject

class CompletePasswordResetUseCase @Inject constructor(private val repository: PasswordResetRepository) {
    suspend operator fun invoke(email: String, code: String, password: String) = repository.complete(email, code, password)
}
