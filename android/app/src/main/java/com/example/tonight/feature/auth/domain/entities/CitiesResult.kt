package com.example.tonight.feature.auth.domain.entities

sealed interface CitiesResult {
    data class Success(val cities: List<City>) : CitiesResult

    enum class Error : CitiesResult {
        InvalidRequest,
        Connection,
        Server,
        InvalidResponse,
    }
}
