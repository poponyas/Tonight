package com.example.tonight.feature.profile.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PatchProfileRequestDto(
    @SerialName("display_name") val displayName: String,
    @SerialName("city_id") val cityId: Long,
    @SerialName("bio") val bio: String?

)
