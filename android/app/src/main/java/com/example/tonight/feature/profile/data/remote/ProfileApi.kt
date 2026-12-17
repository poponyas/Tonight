package com.example.tonight.feature.profile.data.remote

import okhttp3.MultipartBody
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Part

interface ProfileApi {

    @GET("profile")
    suspend fun getProfile(
        @Header("Authorization") authorization: String
    ): Response<ProfileDto>

    @GET("profiles/{user_id}")
    suspend fun getOtherProfile(
        @Header("Authorization") authorization: String,
        @Path("user_id") userId: String,
    ): Response<ProfileDto>

    @PATCH("profile")
    suspend fun patchProfile(
        @Header("Authorization") authorization: String,
        @Body request: JsonObject,
    ): Response<ProfileDto>

    @PUT("profile/interests")
    suspend fun updateProfileInterests(
        @Header("Authorization") authorization: String,
        @Body request: UpdateProfileInterestsRequestDto
    ): Response<ProfileInterestsResponseDto>

    @DELETE("profile/account")
    suspend fun deleteAccount(@Header("Authorization") authorization: String): Response<Unit>

    @DELETE("profile/avatar")
    suspend fun deleteAvatar(@Header("Authorization") authorization: String): Response<Unit>

    @Multipart
    @PUT("profile/avatar")
    suspend fun uploadAvatar(
        @Header("Authorization") authorization: String,
        @Part file: MultipartBody.Part,
    ): Response<Unit>
}
