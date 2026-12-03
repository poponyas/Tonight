package com.example.tonight.feature.auth.data.local

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Keep the names and types of the version 1 payload already stored on devices.
@Serializable
internal class StoredSession(
    @SerialName("user_id") val userId: String,
    @SerialName("access_token") val accessToken: String,
    @SerialName("access_token_expires_at") val accessTokenExpiresAt: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("refresh_token_expires_at") val refreshTokenExpiresAt: String,
)
