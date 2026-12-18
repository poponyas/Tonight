package com.example.tonight.feature.catalog.data.mapper

import com.example.tonight.feature.catalog.data.remote.CategoryDto
import com.example.tonight.feature.catalog.data.remote.CityDto
import com.example.tonight.feature.catalog.data.remote.InterestDto
import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.model.Interest

fun List<CityDto>.toCities(): List<City> {
    return this.map { dto ->
        City(
            id = dto.id,
            name = dto.name,
            regionName = dto.regionName,
            timeZone = dto.timeZone,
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
