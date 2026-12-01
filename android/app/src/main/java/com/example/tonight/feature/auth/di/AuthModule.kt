package com.example.tonight.feature.auth.di

import com.example.tonight.BuildConfig
import com.example.tonight.feature.auth.data.remote.CatalogApi
import com.example.tonight.feature.auth.data.repository.CatalogRepositoryImpl
import com.example.tonight.feature.auth.domain.repository.CatalogRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    abstract fun provideCatalogRepository(
        implementation: CatalogRepositoryImpl,
    ): CatalogRepository

    companion object {
        @Provides
        @Singleton
        fun provideRetrofit(): Retrofit {
            return Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .addConverterFactory(
                    Json {
                        ignoreUnknownKeys = true
                    }.asConverterFactory("application/json".toMediaType()),
                )
                .build()
        }

        @Provides
        @Singleton
        fun provideCatalogApi(retrofit: Retrofit): CatalogApi =
            retrofit.create(CatalogApi::class.java)
    }
}
