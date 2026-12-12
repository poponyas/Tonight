package com.example.tonight.feature.feed.di

import com.example.tonight.feature.feed.data.remote.ActivitiesApi
import com.example.tonight.feature.feed.data.repository.ActivitiesRepositoryImpl
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ActivitiesModule {

    @Binds
    @Singleton
    abstract fun bindActivitiesRepository(
        implementation: ActivitiesRepositoryImpl
    ): ActivitiesRepository

    companion object {

        @Provides
        @Singleton
        fun provideActivitiesApi(
            retrofit: Retrofit
        ): ActivitiesApi {
            return retrofit.create(ActivitiesApi::class.java)
        }
    }
}
