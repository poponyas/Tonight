package com.example.tonight.feature.profile.data.repository

import com.example.tonight.feature.profile.data.mapper.toEntity
import com.example.tonight.feature.profile.data.remote.ProfileApi
import com.example.tonight.feature.profile.domain.repository.ProfileRepository
import com.example.tonight.feature.profile.domain.result.ProfileResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import java.io.IOException
import javax.inject.Inject

class ProfileRepositoryImpl @Inject constructor(
    private val profileApi: ProfileApi,
) : ProfileRepository {

    override suspend fun getProfile(accessToken: String): ProfileResult {
        return try {
            val response = profileApi.getProfile(authorization = "Bearer $accessToken")
            when {
                response.code() == 401 -> ProfileResult.Error.Unauthorized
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
