package com.example.tonight.feature.feed.domain.result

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
