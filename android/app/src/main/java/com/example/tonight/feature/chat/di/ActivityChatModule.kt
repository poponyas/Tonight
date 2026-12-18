package com.example.tonight.feature.chat.di

import com.example.tonight.feature.chat.data.remote.ActivityChatApi
import com.example.tonight.feature.chat.data.repository.ActivityChatRepositoryImpl
import com.example.tonight.feature.chat.domain.repository.ActivityChatRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
abstract class ActivityChatModule {
    @Binds
    abstract fun bindRepository(implementation: ActivityChatRepositoryImpl): ActivityChatRepository

    companion object {
        @Provides
        fun api(retrofit: Retrofit): ActivityChatApi = retrofit.create(ActivityChatApi::class.java)
    }
}
