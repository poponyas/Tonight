package com.example.tonight.feature.auth.data.mapper

import com.example.tonight.feature.auth.data.remote.CityDto
import com.example.tonight.feature.auth.domain.entities.City
import kotlin.collections.map

fun List<CityDto>.toEntity(): List<City> {
    return this.map { dto ->
        City(
            id = dto.id,
            name = dto.name,
            regionName = dto.regionName,
        )
    }
}
