package com.example.tonight.feature.auth.domain.result

sealed interface CompleteRegistrationResult<out T> {
    class Success<T>(val value: T) : CompleteRegistrationResult<T>

    enum class Error : CompleteRegistrationResult<Nothing> {
        InvalidRequest,
        AttemptNotFound,
        AttemptExpired,
        AlreadyCompleted,
        EmailExists,
        InvalidCity,
        Connection,
        Server,
        InvalidResponse,
        Storage,
    }
}
