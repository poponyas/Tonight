package com.example.tonight.feature.catalog.domain.usecase

import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.catalog.domain.repository.CatalogRepository
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import javax.inject.Inject

class GetInterestsUseCase @Inject constructor(
    private val repository: CatalogRepository
) {

    suspend operator fun invoke(
        categoryId: Long
    ): CatalogResult<Interest> = repository.getInterests(categoryId)
}
