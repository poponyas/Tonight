package com.example.tonight.feature.profile.data.remote

import com.example.tonight.feature.auth.data.remote.InterestDto
import kotlinx.serialization.Serializable

@Serializable
data class ProfileInterestsResponseDto(
    val interests: List<InterestDto>,
)
