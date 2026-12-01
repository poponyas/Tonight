package com.example.tonight.feature.auth.domain.repository

import com.example.tonight.feature.auth.domain.entities.CitiesResult

interface CatalogRepository {

    suspend fun getCities(
        search: String? = null,
        limit: Int? = null,
        offset: Long? = null,
    ): CitiesResult
}
