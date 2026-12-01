package com.example.tonight.feature.auth.data.mapper

import com.example.tonight.feature.auth.data.remote.CategoryDto
import com.example.tonight.feature.auth.data.remote.CityDto
import com.example.tonight.feature.auth.data.remote.InterestDto
import com.example.tonight.feature.auth.domain.entities.Category
import com.example.tonight.feature.auth.domain.entities.City
import com.example.tonight.feature.auth.domain.entities.Interest
import kotlin.collections.map

fun List<CityDto>.toCities(): List<City> {
    return this.map { dto ->
        City(
            id = dto.id,
            name = dto.name,
            regionName = dto.regionName,
        )
    }
}

fun List<CategoryDto>.toCategories(): List<Category> {
    return this.map { dto ->
        Category(
            id = dto.id,
            name = dto.name,
            isActive = dto.isActive
        )
    }
}

fun List<InterestDto>.toInterests(): List<Interest> {
    return this.map { dto ->
        Interest(
            id = dto.id,
            categoryId = dto.categoryId,
            name = dto.name,
            isActive = dto.isActive
        )
    }
}
