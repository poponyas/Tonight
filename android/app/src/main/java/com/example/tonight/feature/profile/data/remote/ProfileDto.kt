package com.example.tonight.feature.profile.data.remote

import com.example.tonight.feature.catalog.data.remote.CityDto
import com.example.tonight.feature.catalog.data.remote.InterestDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("city") val city: CityDto,
    @SerialName("bio") val bio: String?,
    @SerialName("interests") val interests: List<InterestDto>,
    @SerialName("avatar_url") val avatarUrl: String?,
)