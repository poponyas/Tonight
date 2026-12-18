package com.example.tonight.feature.catalog.domain.repository

import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.catalog.domain.result.CatalogResult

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
