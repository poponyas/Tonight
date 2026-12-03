package com.example.tonight.feature.auth.domain.result

import com.example.tonight.feature.auth.domain.model.CurrentSession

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
