package com.example.tonight.feature.statistics.domain.result

import com.example.tonight.feature.auth.domain.result.SessionResult

sealed interface StatisticsResult<out T> {
    data class Success<T>(val data: T) : StatisticsResult<T>
    enum class Error : StatisticsResult<Nothing> {
        InvalidPeriod,
        InvalidCity,
        Unauthorized,
        Forbidden,
        Storage,
        Connection,
        Server,
        InvalidResponse
    }
}

fun SessionResult.Error.toStatisticsResultError(): StatisticsResult.Error = when (this) {
    SessionResult.Error.Unauthorized -> StatisticsResult.Error.Unauthorized
    SessionResult.Error.Connection -> StatisticsResult.Error.Connection
    SessionResult.Error.Server -> StatisticsResult.Error.Server
    SessionResult.Error.Storage -> StatisticsResult.Error.Storage
    else -> StatisticsResult.Error.InvalidResponse
}
