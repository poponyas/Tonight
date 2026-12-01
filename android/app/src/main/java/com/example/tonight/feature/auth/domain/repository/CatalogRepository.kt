package com.example.tonight.feature.auth.domain.repository

import com.example.tonight.feature.auth.domain.entities.CatalogResult
import com.example.tonight.feature.auth.domain.entities.Category
import com.example.tonight.feature.auth.domain.entities.City
import com.example.tonight.feature.auth.domain.entities.Interest

interface CatalogRepository {

    suspend fun getCities(
        search: String? = null,
        limit: Int? = null,
        offset: Long? = null,
    ): CatalogResult<City>

    suspend fun getCategories(): CatalogResult<Category>

    suspend fun getInterests(
        categoryId: Long
    ): CatalogResult<Interest>
}
