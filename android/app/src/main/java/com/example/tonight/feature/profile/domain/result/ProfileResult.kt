package com.example.tonight.feature.profile.domain.result

import com.example.tonight.feature.profile.domain.model.Profile

sealed interface ProfileResult {
    data class Success(
        val profile: Profile
    ) : ProfileResult

    enum class Error : ProfileResult {
        Unauthorized,
        NotFound,
        Connection,
        Server,
        InvalidResponse,
        InvalidInput,
        ActiveOrganizedActivity,
    }
}
