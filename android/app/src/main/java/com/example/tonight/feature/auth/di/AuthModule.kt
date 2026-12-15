package com.example.tonight.feature.auth.di

import android.content.Context
import androidx.datastore.core.DataStore
import com.example.tonight.feature.auth.data.local.DataStoreAuthSessionStore
import com.example.tonight.feature.auth.data.local.LocalOnboardingProgressStore
import com.example.tonight.feature.auth.data.local.StoredSession
import com.example.tonight.feature.auth.data.local.createSessionDataStore
import com.example.tonight.feature.auth.data.remote.AuthApi
import com.example.tonight.feature.auth.data.remote.CatalogApi
import com.example.tonight.feature.auth.data.repository.PasswordResetRepositoryImpl
import com.example.tonight.feature.auth.domain.repository.PasswordResetRepository
import com.example.tonight.feature.auth.data.repository.CatalogRepositoryImpl
import com.example.tonight.feature.auth.data.repository.RegistrationRepositoryImpl
import com.example.tonight.feature.auth.data.repository.SessionRepositoryImpl
import com.example.tonight.feature.auth.domain.repository.CatalogRepository
import com.example.tonight.feature.auth.domain.repository.RegistrationRepository
import com.example.tonight.feature.auth.domain.repository.SessionRepository
import com.example.tonight.feature.auth.domain.session.AuthSessionStore
import com.example.tonight.feature.auth.domain.session.OnboardingProgressStore
import com.example.tonight.feature.auth.domain.session.SessionManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    abstract fun bindPasswordResetRepository(implementation: PasswordResetRepositoryImpl): PasswordResetRepository

    @Binds
    abstract fun bindRegistrationRepository(
        implementation: RegistrationRepositoryImpl
    ): RegistrationRepository

    @Binds
    abstract fun bindSessionRepository(
        implementation: SessionRepositoryImpl
    ): SessionRepository

    @Binds
    @Singleton
    abstract fun bindSessionStore(
        implementation: DataStoreAuthSessionStore
    ): AuthSessionStore

    @Binds
    abstract fun bindOnboardingStore(
        implementation: LocalOnboardingProgressStore
    ): OnboardingProgressStore

    @Binds
    abstract fun bindCatalogRepository(
        implementation: CatalogRepositoryImpl,
    ): CatalogRepository

    companion object {
        @Provides
        @Singleton
        fun provideSessionManager(
            repository: SessionRepository,
            store: AuthSessionStore,
            onboarding: OnboardingProgressStore,
        ): SessionManager = SessionManager(repository, store, onboarding)

        @Provides
        @Singleton
        fun provideCatalogApi(retrofit: Retrofit): CatalogApi =
            retrofit.create(CatalogApi::class.java)

        @Provides
        @Singleton
        fun provideAuthApi(retrofit: Retrofit): AuthApi =
            retrofit.create(AuthApi::class.java)

        @Provides
        @Singleton
        internal fun provideSessionDataStore(
            @ApplicationContext context: Context
        ): DataStore<StoredSession?> =
            createSessionDataStore(context)
    }
}
