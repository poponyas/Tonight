package com.example.tonight.feature.auth.domain.result

import com.example.tonight.feature.auth.domain.model.RegistrationAttempt

sealed interface StartRegistrationResult {
    class Success(val attempt: RegistrationAttempt) : StartRegistrationResult

    enum class Error : StartRegistrationResult {
        InvalidEmail,
        InvalidPassword,
        EmailExists,
        TooSoon,
        InvalidRequest,
        Connection,
        Server,
        InvalidResponse,
    }
}
