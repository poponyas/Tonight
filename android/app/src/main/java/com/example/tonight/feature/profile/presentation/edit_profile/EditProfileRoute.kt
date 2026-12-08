package com.example.tonight.feature.profile.presentation.edit_profile

import kotlinx.serialization.Serializable

@Serializable
internal data class EditProfileRoute(
    val name: String,
    val cityId: Long,
    val cityName: String,
    val regionName: String,
    val bio: String,
)
