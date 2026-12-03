package com.example.tonight.feature.auth.domain.repository

import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.model.CurrentSession
import com.example.tonight.feature.auth.domain.result.SessionResult

interface SessionRepository {
    suspend fun login(email: String, password: String): SessionResult<AuthSession>
    suspend fun currentSession(accessToken: String): SessionResult<CurrentSession>
    suspend fun refresh(refreshToken: String): SessionResult<AuthSession>
    suspend fun logout(accessToken: String): SessionResult<Unit>
}
