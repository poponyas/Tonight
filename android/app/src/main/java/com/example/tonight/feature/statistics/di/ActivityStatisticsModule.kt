package com.example.tonight.feature.statistics.di

import com.example.tonight.feature.statistics.data.remote.ActivityStatisticsApi
import com.example.tonight.feature.statistics.data.repository.ActivityStatisticsRepositoryImpl
import com.example.tonight.feature.statistics.domain.repository.ActivityStatisticsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ActivityStatisticsModule {
    @Binds
    abstract fun bindRepository(implementation: ActivityStatisticsRepositoryImpl): ActivityStatisticsRepository

    companion object {
        @Provides
        fun provideApi(retrofit: Retrofit): ActivityStatisticsApi = retrofit.create(ActivityStatisticsApi::class.java)
    }
}
