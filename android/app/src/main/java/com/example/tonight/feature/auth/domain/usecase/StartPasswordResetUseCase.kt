package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.repository.PasswordResetRepository
import javax.inject.Inject

class StartPasswordResetUseCase @Inject constructor(private val repository: PasswordResetRepository) {
    suspend operator fun invoke(email: String) = repository.start(email)
}
