package com.example.tonight.feature.auth.domain.session

import com.example.tonight.feature.auth.domain.model.AuthSession
import java.util.UUID

interface AuthSessionStore {
    suspend fun read(): AuthSession?
    suspend fun write(session: AuthSession)
    suspend fun clear()
}

interface OnboardingProgressStore {
    suspend fun isComplete(userId: UUID): Boolean
    suspend fun markComplete(userId: UUID)
}
