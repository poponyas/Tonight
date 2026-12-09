package com.example.tonight.feature.auth.domain.result

sealed interface SessionResult<out T> {
    data class Success<T>(val value: T) : SessionResult<T>

    enum class Error : SessionResult<Nothing> {
        InvalidCredentials,
        InvalidEmail,
        Unauthorized,
        InvalidRequest,
        Connection,
        Server,
        InvalidResponse,
        Storage,
    }
}
