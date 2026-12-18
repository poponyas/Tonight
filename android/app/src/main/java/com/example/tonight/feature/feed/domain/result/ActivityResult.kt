package com.example.tonight.feature.feed.domain.result

import com.example.tonight.feature.auth.domain.result.SessionResult
sealed interface ActivityResult<out T> {
    data class Success<T>(val data: T) : ActivityResult<T>
    enum class Error : ActivityResult<Nothing> {
        InvalidRequest,
        InvalidInput,
        InvalidCategory,
        InvalidCity,
        InvalidInterests,
        InvalidStartsAt,
        InvalidEndsAt,
        Unauthorized,
        Storage,
        NotFound,
        WaitlistRequired,
        ScheduleConflict,
        AlreadyRegistered,
        ActivityStarted,
        ActivityCancelled,
        ActivityForbidden,
        ActivityHasParticipants,
        Conflict,
        Connection,
        Server,
        InvalidResponse
    }
}

fun SessionResult.Error.toActivityResultError(): ActivityResult.Error = when (this) {
    SessionResult.Error.Unauthorized -> ActivityResult.Error.Unauthorized
    SessionResult.Error.Connection -> ActivityResult.Error.Connection
    SessionResult.Error.Server -> ActivityResult.Error.Server
    SessionResult.Error.Storage -> ActivityResult.Error.Storage
    else -> ActivityResult.Error.InvalidResponse
}
