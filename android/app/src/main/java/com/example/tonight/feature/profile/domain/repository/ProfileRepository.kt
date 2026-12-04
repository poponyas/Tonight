package com.example.tonight.feature.profile.domain.repository

import com.example.tonight.feature.profile.domain.result.ProfileResult

interface ProfileRepository {

    suspend fun getProfile(accessToken: String): ProfileResult
}
