package com.example.tonight.feature.profile.domain.result

import com.example.tonight.feature.auth.domain.model.Interest

sealed interface UpdateProfileInterestsResult {
    data class Success(val interests: List<Interest>) : UpdateProfileInterestsResult

    data class Failure(val reason: ProfileResult.Error) : UpdateProfileInterestsResult
}
