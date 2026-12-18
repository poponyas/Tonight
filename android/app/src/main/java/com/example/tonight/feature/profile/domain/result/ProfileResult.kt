package com.example.tonight.feature.profile.domain.result

import com.example.tonight.feature.auth.domain.result.SessionResult

sealed interface ProfileResult<out T> {
    data class Success<T>(val data: T) : ProfileResult<T>

    enum class Error : ProfileResult<Nothing> {
        UnreadableFile,
        InvalidFile,
        TooLarge,
        UnsupportedFormat,
        Unauthorized,
        Storage,
        NotFound,
        Connection,
        Server,
        InvalidResponse,
        InvalidInput,
        ActiveOrganizedActivity,
    }
}

fun SessionResult.Error.toProfileResultError(): ProfileResult.Error = when (this) {
    SessionResult.Error.Unauthorized -> ProfileResult.Error.Unauthorized
    SessionResult.Error.Connection -> ProfileResult.Error.Connection
    SessionResult.Error.Server -> ProfileResult.Error.Server
    SessionResult.Error.Storage -> ProfileResult.Error.Storage
    else -> ProfileResult.Error.InvalidResponse
}
