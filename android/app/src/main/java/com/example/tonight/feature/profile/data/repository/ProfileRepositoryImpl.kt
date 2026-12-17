package com.example.tonight.feature.profile.data.repository

import android.content.Context
import android.net.Uri
import com.example.tonight.feature.auth.data.mapper.toInterests
import com.example.tonight.feature.profile.data.mapper.toEntity
import com.example.tonight.feature.profile.data.remote.AvatarTooLargeException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.example.tonight.feature.profile.data.remote.ProfileApi
import com.example.tonight.feature.profile.data.remote.ProfileDto
import com.example.tonight.feature.profile.data.remote.UpdateProfileInterestsRequestDto
import com.example.tonight.feature.profile.data.remote.createAvatarPart
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.result.UpdateProfileInterestsResult
import com.example.tonight.feature.profile.domain.result.UpdateProfileInterestsResult.Failure
import com.example.tonight.feature.profile.domain.result.UpdateProfileInterestsResult.Success
import com.example.tonight.feature.profile.domain.result.UploadAvatarResult
import com.example.tonight.feature.profile.domain.result.UploadAvatarResult.Error as AvatarError
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject
import androidx.core.net.toUri
import java.util.UUID

class ProfileRepositoryImpl @Inject constructor(
    private val profileApi: ProfileApi,
    @ApplicationContext private val context: Context,
) : ProfileRepository {

    override suspend fun getProfile(accessToken: String): ProfileResult = requestProfile {
        profileApi.getProfile(authorization = "Bearer $accessToken")
    }

    override suspend fun getOtherProfile(accessToken: String, userId: UUID): ProfileResult = requestProfile {
        profileApi.getOtherProfile("Bearer $accessToken", userId.toString())
    }

    override suspend fun patchProfile(
        accessToken: String,
        displayName: String?,
        cityId: Long?,
        bio: String?,
        bioChanged: Boolean,
    ): ProfileResult = requestProfile {
        profileApi.patchProfile(
            authorization = "Bearer $accessToken",
            request = buildJsonObject {
                displayName?.let { put("display_name", it) }
                cityId?.let { put("city_id", it) }
                if (bioChanged) put("bio", bio?.let { JsonPrimitive(it) } ?: JsonNull)
            },
        )
    }

    override suspend fun updateProfileInterests(
        accessToken: String,
        interestIds: List<Long>,
    ): UpdateProfileInterestsResult {
        return try {
            val response = profileApi.updateProfileInterests(
                authorization = "Bearer $accessToken",
                request = UpdateProfileInterestsRequestDto(interestIds),
            )

            when {
                response.code() == 401 -> Failure(ProfileResult.Error.Unauthorized)
                response.code() == 422 -> Failure(ProfileResult.Error.InvalidInput)
                response.code() in 500..599 -> Failure(ProfileResult.Error.Server)
                !response.isSuccessful -> Failure(ProfileResult.Error.InvalidResponse)
                else -> {
                    val dto = response.body() ?: return Failure(ProfileResult.Error.InvalidResponse)
                    Success(dto.interests.toInterests())
                }
            }
        } catch (_: SerializationException) {
            Failure(ProfileResult.Error.InvalidResponse)
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            Failure(ProfileResult.Error.Connection)
        }
    }

    override suspend fun uploadAvatar(
        accessToken: String,
        photoUri: String,
    ): UploadAvatarResult {
        val file = try {
            createAvatarPart(context.contentResolver, photoUri.toUri())
        } catch (_: AvatarTooLargeException) {
            return UploadAvatarResult.Failure(AvatarError.TooLarge)
        } catch (_: IllegalArgumentException) {
            return UploadAvatarResult.Failure(AvatarError.InvalidFile)
        } catch (_: SecurityException) {
            return UploadAvatarResult.Failure(AvatarError.UnreadableFile)
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            return UploadAvatarResult.Failure(AvatarError.UnreadableFile)
        }

        return try {
            val response = profileApi.uploadAvatar(
                authorization = "Bearer $accessToken",
                file = file,
            )
            when (response.code()) {
                204 -> UploadAvatarResult.Success
                400 -> UploadAvatarResult.Failure(AvatarError.InvalidFile)
                401 -> UploadAvatarResult.Failure(AvatarError.Unauthorized)
                413 -> UploadAvatarResult.Failure(AvatarError.TooLarge)
                415 -> UploadAvatarResult.Failure(AvatarError.UnsupportedFormat)
                in 500..599 -> UploadAvatarResult.Failure(AvatarError.Server)
                else -> UploadAvatarResult.Failure(AvatarError.InvalidResponse)
            }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            UploadAvatarResult.Failure(AvatarError.Connection)
        }
    }

    override suspend fun deleteAccount(accessToken: String): ProfileResult.Error? {
        return try {
            when (profileApi.deleteAccount("Bearer $accessToken").code()) {
                409 -> ProfileResult.Error.ActiveOrganizedActivity
                204 -> null
                401 -> ProfileResult.Error.Unauthorized
                in 500..599 -> ProfileResult.Error.Server
                else -> ProfileResult.Error.InvalidResponse
            }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ProfileResult.Error.Connection
        }
    }

    override suspend fun deleteAvatar(accessToken: String): ProfileResult.Error? {
        return try {
            when (profileApi.deleteAvatar(authorization = "Bearer $accessToken").code()) {
                204 -> null
                401 -> ProfileResult.Error.Unauthorized
                in 500..599 -> ProfileResult.Error.Server
                else -> ProfileResult.Error.InvalidResponse
            }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ProfileResult.Error.Connection
        }
    }

    private suspend fun requestProfile(
        request: suspend () -> Response<ProfileDto>,
    ): ProfileResult {
        return try {
            val response = request()
            when {
                response.code() == 401 -> ProfileResult.Error.Unauthorized
                response.code() == 404 -> ProfileResult.Error.NotFound
                response.code() == 422 -> ProfileResult.Error.InvalidInput
                response.code() in 500..599 -> ProfileResult.Error.Server
                !response.isSuccessful -> ProfileResult.Error.InvalidResponse
                else -> {
                    val dto = response.body() ?: return ProfileResult.Error.InvalidResponse
                    val profile = try {
                        dto.toEntity()
                    } catch (_: IllegalArgumentException) {
                        return ProfileResult.Error.InvalidResponse
                    }
                    ProfileResult.Success(profile)
                }
            }
        } catch (_: SerializationException) {
            ProfileResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ProfileResult.Error.Connection
        }
    }
}
