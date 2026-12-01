package com.example.tonight.feature.auth.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class InterestDto(
    @SerialName("id") val id: Long,
    @SerialName("category_id") val categoryId: Long,
    @SerialName("name") val name: String,
    @SerialName("is_active") val isActive: Boolean
)
