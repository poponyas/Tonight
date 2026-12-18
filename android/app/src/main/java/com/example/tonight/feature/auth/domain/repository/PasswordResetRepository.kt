package com.example.tonight.feature.auth.domain.repository

sealed interface ResetResult {
    data object Success : ResetResult

    enum class Error : ResetResult {
        InvalidEmail,
        InvalidPassword,
        InvalidCode,
        Connection,
        Server,
        InvalidRequest,
    }
}

interface PasswordResetRepository {
    suspend fun start(email: String): ResetResult
    suspend fun complete(email: String, code: String, password: String): ResetResult
}
