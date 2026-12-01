package com.example.tonight.feature.auth.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CityDto(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("region_name") val regionName: String
)
