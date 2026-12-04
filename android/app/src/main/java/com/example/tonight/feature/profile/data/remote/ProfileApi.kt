package com.example.tonight.feature.profile.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

interface ProfileApi {

    @GET("profile")
    suspend fun getProfile(
        @Header("Authorization") authorization: String
    ): Response<ProfileDto>
}
