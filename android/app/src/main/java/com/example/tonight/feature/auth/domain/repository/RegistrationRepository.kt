package com.example.tonight.feature.auth.domain.repository

import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.result.CompleteRegistrationResult
import com.example.tonight.feature.auth.domain.result.RegistrationCodeResult
import com.example.tonight.feature.auth.domain.result.StartRegistrationResult

interface RegistrationRepository {
    suspend fun startRegistration(email: String, password: String): StartRegistrationResult
    suspend fun verifyRegistrationCode(token: String, code: String): RegistrationCodeResult
    suspend fun resendRegistrationCode(token: String): RegistrationCodeResult

    suspend fun completeRegistration(
        token: String,
        displayName: String,
        cityId: Long,
        interestIds: List<Long>,
    ): CompleteRegistrationResult<AuthSession>
}
