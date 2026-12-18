package com.example.tonight.feature.profile.data.repository

import android.content.Context
import androidx.core.net.toUri
import com.example.tonight.feature.catalog.data.mapper.toInterests
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.profile.data.mapper.toEntity
import com.example.tonight.feature.profile.data.remote.AvatarTooLargeException
import com.example.tonight.feature.profile.data.remote.ProfileApi
import com.example.tonight.feature.profile.data.remote.ProfileDto
import com.example.tonight.feature.profile.data.remote.UpdateProfileInterestsRequestDto
import com.example.tonight.feature.profile.data.remote.createAvatarPart
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import retrofit2.Response

class ProfileRepositoryImpl @Inject constructor(
    private val profileApi: ProfileApi,
    @param:ApplicationContext private val context: Context,
) : ProfileRepository {

    override suspend fun getProfile(accessToken: String): ProfileResult<Profile> = requestProfile {
        profileApi.getProfile(authorization = "Bearer $accessToken")
    }

    override suspend fun getOtherProfile(accessToken: String, userId: UUID): ProfileResult<Profile> = requestProfile {
        profileApi.getOtherProfile("Bearer $accessToken", userId.toString())
    }

    override suspend fun patchProfile(
        accessToken: String,
        displayName: String?,
        cityId: Long?,
        bio: String?,
        bioChanged: Boolean,
    ): ProfileResult<Profile> = requestProfile {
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
    ): ProfileResult<List<Interest>> {
        return try {
            val response = profileApi.updateProfileInterests(
                authorization = "Bearer $accessToken",
                request = UpdateProfileInterestsRequestDto(interestIds),
            )

            when {
                response.code() == 401 -> ProfileResult.Error.Unauthorized
                response.code() == 422 -> ProfileResult.Error.InvalidInput
                response.code() in 500..599 -> ProfileResult.Error.Server
                !response.isSuccessful -> ProfileResult.Error.InvalidResponse
                else -> {
                    val dto = response.body() ?: return ProfileResult.Error.InvalidResponse
                    ProfileResult.Success(dto.interests.toInterests())
                }
            }
        } catch (_: SerializationException) {
            ProfileResult.Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ProfileResult.Error.Connection
        }
    }

    override suspend fun uploadAvatar(
        accessToken: String,
        photoUri: String,
    ): ProfileResult<Unit> {
        val file = try {
            createAvatarPart(context.contentResolver, photoUri.toUri())
        } catch (_: AvatarTooLargeException) {
            return ProfileResult.Error.TooLarge
        } catch (_: IllegalArgumentException) {
            return ProfileResult.Error.InvalidFile
        } catch (_: SecurityException) {
            return ProfileResult.Error.UnreadableFile
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            return ProfileResult.Error.UnreadableFile
        }

        return try {
            val response = profileApi.uploadAvatar(
                authorization = "Bearer $accessToken",
                file = file,
            )
            when (response.code()) {
                204 -> ProfileResult.Success(Unit)
                400 -> ProfileResult.Error.InvalidFile
                401 -> ProfileResult.Error.Unauthorized
                413 -> ProfileResult.Error.TooLarge
                415 -> ProfileResult.Error.UnsupportedFormat
                in 500..599 -> ProfileResult.Error.Server
                else -> ProfileResult.Error.InvalidResponse
            }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ProfileResult.Error.Connection
        }
    }

    override suspend fun deleteAccount(accessToken: String): ProfileResult<Unit> {
        return try {
            when (profileApi.deleteAccount("Bearer $accessToken").code()) {
                409 -> ProfileResult.Error.ActiveOrganizedActivity
                204 -> ProfileResult.Success(Unit)
                401 -> ProfileResult.Error.Unauthorized
                in 500..599 -> ProfileResult.Error.Server
                else -> ProfileResult.Error.InvalidResponse
            }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ProfileResult.Error.Connection
        }
    }

    override suspend fun deleteAvatar(accessToken: String): ProfileResult<Unit> {
        return try {
            when (profileApi.deleteAvatar(authorization = "Bearer $accessToken").code()) {
                204 -> ProfileResult.Success(Unit)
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
    ): ProfileResult<Profile> {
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
