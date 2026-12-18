package com.example.tonight.feature.profile.domain.model

import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.model.Interest
import java.util.UUID

data class Profile(
    val userId: UUID,
    val displayName: String,
    val city: City,
    val bio: String?,
    val interests: List<Interest>,
    val avatarUrl: String?
)
