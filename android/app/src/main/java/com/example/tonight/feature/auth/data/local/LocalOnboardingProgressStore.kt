package com.example.tonight.feature.auth.data.local

import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.tonight.feature.auth.domain.session.OnboardingProgressStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject

private const val ONBOARDING_STORE_NAME = "onboarding"

private val Context.onboardingDataStore by preferencesDataStore(
    name = ONBOARDING_STORE_NAME,
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(context, ONBOARDING_STORE_NAME))
    },
)

class LocalOnboardingProgressStore @Inject constructor(
    @ApplicationContext context: Context,
) : OnboardingProgressStore {
    private val dataStore = context.onboardingDataStore

    override suspend fun isComplete(userId: UUID): Boolean {
        return dataStore.data.first()[booleanPreferencesKey(userId.toString())] ?: false
    }

    override suspend fun markComplete(userId: UUID) {
        dataStore.edit { preferences ->
            preferences[booleanPreferencesKey(userId.toString())] = true
        }
    }
}
