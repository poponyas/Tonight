package com.example.tonight.feature.profile.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UpdateProfileInterestsRequestDto(
    @SerialName("interest_ids") val interestIds: List<Long>
)
