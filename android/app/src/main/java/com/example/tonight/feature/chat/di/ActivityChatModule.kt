package com.example.tonight.feature.chat.di

import com.example.tonight.feature.chat.data.ActivityChatApi
import com.example.tonight.feature.chat.data.ActivityChatRepositoryImpl
import com.example.tonight.feature.chat.domain.ActivityChatRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ActivityChatModule {
    @Binds
    abstract fun bindRepository(implementation: ActivityChatRepositoryImpl): ActivityChatRepository

    companion object {
        @Provides
        fun api(retrofit: Retrofit): ActivityChatApi = retrofit.create(ActivityChatApi::class.java)
    }
}
