package com.example.tonight.feature.auth.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface AuthApi {

    @POST("auth/password-reset/start")
    suspend fun startPasswordReset(@Body request: PasswordResetStartDto): Response<PasswordResetStartResponseDto>

    @POST("auth/password-reset/complete")
    suspend fun completePasswordReset(@Body request: PasswordResetCompleteDto): Response<Unit>

    @POST("auth/registration/start")
    suspend fun startRegistration(
        @Body request: StartRegistrationRequestDto,
    ): Response<StartRegistrationResponseDto>

    @POST("auth/registration/verify")
    suspend fun verifyRegistrationCode(
        @Body request: VerifyCodeRequestDto
    ): Response<Unit>

    @POST("auth/registration/resend")
    suspend fun resendRegistrationCode(
        @Body request: ResendCodeRequestDto
    ): Response<Unit>

    @POST("auth/registration/complete")
    suspend fun completeRegistration(
        @Body request: CompleteRegistrationRequestDto
    ): Response<AuthTokensResponseDto>

    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): Response<AuthTokensResponseDto>

    @GET("auth/session")
    suspend fun currentSession(
        @Header("Authorization") authorization: String
    ): Response<CurrentSessionDto>

    @POST("auth/refresh")
    suspend fun refresh(
        @Body request: RefreshTokenRequestDto
    ): Response<AuthTokensResponseDto>

    @POST("auth/logout")
    suspend fun logout(
        @Header(
            "Authorization"
        ) authorization: String
    ): Response<Unit>
}
