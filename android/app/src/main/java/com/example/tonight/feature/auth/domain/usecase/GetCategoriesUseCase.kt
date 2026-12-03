package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.result.CatalogResult
import com.example.tonight.feature.auth.domain.model.Category
import com.example.tonight.feature.auth.domain.repository.CatalogRepository
import javax.inject.Inject

class GetCategoriesUseCase @Inject constructor(
    private val repository: CatalogRepository
) {

    suspend operator fun invoke(): CatalogResult<Category> = repository.getCategories()
}
