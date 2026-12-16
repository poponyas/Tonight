package com.example.tonight.di

import com.example.tonight.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient()

    @Provides
    @Singleton
    fun provideHttpClient(): OkHttpClient = httpClient

    @Provides
    @Singleton
    fun provideRetrofit(): Retrofit = Retrofit.Builder()
        .client(httpClient)
        .baseUrl(BuildConfig.API_BASE_URL)
        .addConverterFactory(
            json.asConverterFactory("application/json".toMediaType()),
        )
        .build()
}
