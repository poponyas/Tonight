package com.example.tonight.feature.auth.domain.entities

sealed interface CatalogResult<out T> {
    data class Success<T>(val data: List<T>) : CatalogResult<T>

    enum class Error : CatalogResult<Nothing> {
        InvalidRequest,
        Connection,
        Server,
        InvalidResponse,
    }
}
