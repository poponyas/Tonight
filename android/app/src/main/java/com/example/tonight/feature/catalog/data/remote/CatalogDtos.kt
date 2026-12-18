package com.example.tonight.feature.catalog.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CityDto(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("region_name") val regionName: String,
    @SerialName("time_zone") val timeZone: String? = null,
)

@Serializable
data class CategoryDto(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("is_active") val isActive: Boolean
)

@Serializable
data class InterestDto(
    @SerialName("id") val id: Long,
    @SerialName("category_id") val categoryId: Long,
    @SerialName("name") val name: String,
    @SerialName("is_active") val isActive: Boolean
)
