package com.example.tonight.feature.catalog.domain.usecase

import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.feature.catalog.domain.repository.CatalogRepository
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import javax.inject.Inject

class GetCategoriesUseCase @Inject constructor(
    private val repository: CatalogRepository
) {

    suspend operator fun invoke(): CatalogResult<Category> = repository.getCategories()
}
