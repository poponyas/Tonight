package com.example.tonight.feature.catalog.domain.usecase

import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.repository.CatalogRepository
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import javax.inject.Inject

class GetCitiesUseCase @Inject constructor(
    private val repository: CatalogRepository,
) {

    suspend fun withTimeZone(city: City): City {
        if (city.timeZone != null) return city
        val result = invoke(search = city.name, limit = 100)
        return (result as? CatalogResult.Success)?.data?.firstOrNull { it.id == city.id } ?: city
    }

    suspend operator fun invoke(
        search: String? = null,
        limit: Int? = null,
        offset: Long? = null,
    ): CatalogResult<City> = repository.getCities(search, limit, offset)
}
