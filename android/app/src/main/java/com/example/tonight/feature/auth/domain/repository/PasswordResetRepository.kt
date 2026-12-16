
package com.example.tonight.feature.auth.domain.repository

enum class ResetResult {
    Success,
    InvalidEmail,
    InvalidPassword,
    InvalidCode,
    Connection,
    Server,
    InvalidRequest,
}

interface PasswordResetRepository {
    suspend fun start(email: String): ResetResult
    suspend fun complete(email: String, code: String, password: String): ResetResult
}
