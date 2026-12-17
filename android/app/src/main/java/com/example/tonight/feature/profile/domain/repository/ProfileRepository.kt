package com.example.tonight.feature.profile.domain.repository

import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.result.UpdateProfileInterestsResult
import com.example.tonight.feature.profile.domain.result.UploadAvatarResult
import java.util.UUID

interface ProfileRepository {

    suspend fun getProfile(accessToken: String): ProfileResult

    suspend fun getOtherProfile(accessToken: String, userId: UUID): ProfileResult

    suspend fun patchProfile(
        accessToken: String,
        displayName: String?,
        cityId: Long?,
        bio: String?,
        bioChanged: Boolean,
    ): ProfileResult

    suspend fun updateProfileInterests(
        accessToken: String,
        interestIds: List<Long>,
    ): UpdateProfileInterestsResult

    suspend fun deleteAccount(accessToken: String): ProfileResult.Error?

    suspend fun deleteAvatar(accessToken: String): ProfileResult.Error?

    suspend fun uploadAvatar(
        accessToken: String,
        photoUri: String,
    ): UploadAvatarResult
}
