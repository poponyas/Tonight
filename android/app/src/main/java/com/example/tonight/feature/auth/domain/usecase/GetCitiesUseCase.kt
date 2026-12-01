package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.entities.CatalogResult
import com.example.tonight.feature.auth.domain.entities.City
import com.example.tonight.feature.auth.domain.repository.CatalogRepository
import javax.inject.Inject

class GetCitiesUseCase @Inject constructor(
    private val repository: CatalogRepository,
) {

    suspend operator fun invoke(
        search: String? = null,
        limit: Int? = null,
        offset: Long? = null,
    ): CatalogResult<City> = repository.getCities(search, limit, offset)
}
