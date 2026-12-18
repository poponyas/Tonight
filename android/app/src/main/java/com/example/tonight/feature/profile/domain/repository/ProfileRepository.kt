package com.example.tonight.feature.profile.domain.repository

import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.domain.result.ProfileResult
import java.util.UUID

interface ProfileRepository {

    suspend fun getProfile(accessToken: String): ProfileResult<Profile>

    suspend fun getOtherProfile(accessToken: String, userId: UUID): ProfileResult<Profile>

    suspend fun patchProfile(
        accessToken: String,
        displayName: String?,
        cityId: Long?,
        bio: String?,
        bioChanged: Boolean,
    ): ProfileResult<Profile>

    suspend fun updateProfileInterests(
        accessToken: String,
        interestIds: List<Long>,
    ): ProfileResult<List<Interest>>

    suspend fun deleteAccount(accessToken: String): ProfileResult<Unit>

    suspend fun deleteAvatar(accessToken: String): ProfileResult<Unit>

    suspend fun uploadAvatar(
        accessToken: String,
        photoUri: String,
    ): ProfileResult<Unit>
}
