package com.example.tonight.feature.auth.domain.result

sealed interface RegistrationCodeResult {
    data object Success : RegistrationCodeResult

    enum class Error : RegistrationCodeResult {
        InvalidRequest,
        AttemptNotFound,
        AttemptExpired,
        AlreadyVerified,
        AlreadyCompleted,
        InvalidCode,
        CodeExpired,
        AttemptsExceeded,
        TooSoon,
        Connection,
        Server,
        InvalidResponse,
    }
}
