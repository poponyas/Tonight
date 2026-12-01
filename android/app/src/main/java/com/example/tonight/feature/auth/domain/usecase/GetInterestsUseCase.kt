package com.example.tonight.feature.auth.domain.usecase

import com.example.tonight.feature.auth.domain.entities.CatalogResult
import com.example.tonight.feature.auth.domain.entities.Interest
import com.example.tonight.feature.auth.domain.repository.CatalogRepository
import javax.inject.Inject

class GetInterestsUseCase @Inject constructor(
    private val repository: CatalogRepository
) {

    suspend operator fun invoke(
        categoryId: Long
    ): CatalogResult<Interest> = repository.getInterests(categoryId)
}
