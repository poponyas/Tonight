package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.result.CatalogResult
import com.example.tonight.feature.auth.domain.model.Interest
import com.example.tonight.feature.auth.domain.repository.CatalogRepository
import javax.inject.Inject

class GetInterestsUseCase @Inject constructor(
    private val repository: CatalogRepository
) {

    suspend operator fun invoke(
        categoryId: Long
    ): CatalogResult<Interest> = repository.getInterests(categoryId)
}
