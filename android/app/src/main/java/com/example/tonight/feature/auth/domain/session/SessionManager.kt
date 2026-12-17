package com.example.tonight.feature.auth.domain.session

import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.model.CurrentSession
import com.example.tonight.feature.auth.domain.repository.SessionRepository
import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.result.SessionResult.Error
import com.example.tonight.feature.auth.domain.result.SessionResult.Success
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.util.UUID

data class ActiveAccount(
    val userId: UUID,
    val onboardingComplete: Boolean
)

class SessionManager(
    private val repository: SessionRepository,
    private val store: AuthSessionStore,
    private val onboarding: OnboardingProgressStore,
) {
    private val mutex = Mutex()
    private var credentials: AuthSession? = null
    private val activeAccount = MutableStateFlow<ActiveAccount?>(null)
    val account = activeAccount.asStateFlow()

    suspend fun currentAccessToken(): String? = sessionForRequest()?.accessToken

    internal suspend fun <T> requestWithAccessToken(
        unauthorized: T,
        request: suspend (String) -> T,
    ): T {
        val session = sessionForRequest() ?: return unauthorized
        val result = request(session.accessToken)
        if (result != unauthorized) return result

        val updated = mutex.withLock {
            val current = credentials ?: return@withLock null
            if (current.userId != session.userId) return@withLock null
            if (current === session) renewForRequest(current) else current
        } ?: return result

        return request(updated.accessToken)
    }

    suspend fun hasAdminAccess(userId: UUID): Boolean {
        val result = requestWithAccessToken<SessionResult<CurrentSession>>(
            unauthorized = Error.Unauthorized,
            request = repository::currentSession,
        )
        return result is Success && result.value.userId == userId && result.value.isAdmin
    }

    private suspend fun sessionForRequest(): AuthSession? = mutex.withLock {
        val session = credentials ?: return@withLock null
        if (session.accessTokenExpiresAt.isAfter(Instant.now().plusSeconds(5))) {
            session
        } else {
            renewForRequest(session)
        }
    }

    private suspend fun renewForRequest(session: AuthSession): AuthSession? {
        return try {
            // Other requests share the rotation. Cancellation must not lose the new refresh token.
            withContext(NonCancellable) {
                when (val renewed = rotate(session)) {
                    is Success -> renewed.value
                    Error.Unauthorized -> {
                        discard()
                        null
                    }
                    is Error -> null
                }
            }
        } catch (_: IOException) {
            null
        }
    }

    suspend fun establish(
        session: AuthSession
    ): SessionResult<Unit> = serialized {

        val completed = onboarding.isComplete(session.userId)

        withContext(NonCancellable) {
            store.write(session)
            credentials = session
            activeAccount.value = ActiveAccount(
                session.userId,
                completed
            )
        }
        Success(Unit)
    }

    suspend fun restore(): SessionResult<Unit> = serialized {
        val saved = credentials ?: store.read() ?: return@serialized Success(Unit)
        val initialCheck = validate(saved)
        if (initialCheck != Error.Unauthorized) return@serialized initialCheck

        when (val renewed = rotate(saved)) {
            is Success -> {
                val checked = validate(renewed.value)
                if (checked == Error.Unauthorized) discard() else checked
            }

            Error.Unauthorized -> discard()
            is Error -> renewed
        }
    }

    suspend fun clearDeletedAccount(): SessionResult<Unit> = serialized { discard() }

    suspend fun logout(): SessionResult<Unit> = serialized {
        val session = credentials ?: return@serialized discard()
        val first = repository.logout(session.accessToken)
        when (first) {
            is Success -> discard()
            Error.Unauthorized -> when (val renewed = rotate(session)) {
                is Success -> when (val retry = repository.logout(renewed.value.accessToken)) {
                    is Success -> discard()
                    is Error -> retry
                }

                Error.Unauthorized -> discard()
                is Error -> renewed
            }

            is Error -> first
        }
    }

    suspend fun finishOnboarding(): SessionResult<Unit> = serialized {
        val account = activeAccount.value ?: return@serialized Error.Unauthorized
        withContext(NonCancellable) {
            onboarding.markComplete(account.userId)
            activeAccount.value = account.copy(onboardingComplete = true)
        }
        Success(Unit)
    }

    private suspend fun validate(
        session: AuthSession
    ): SessionResult<Unit> = when (
        val result = repository.currentSession(session.accessToken)
    ) {
        is Success -> {
            if (result.value.userId != session.userId) {
                Error.InvalidResponse
            } else {
                val completed = onboarding.isComplete(session.userId)
                credentials = session
                activeAccount.value = ActiveAccount(
                    session.userId,
                    completed
                )
                Success(Unit)
            }
        }

        is Error -> result
    }

    private suspend fun rotate(
        session: AuthSession
    ): SessionResult<AuthSession> = when (
        val refreshed = repository.refresh(session.refreshToken)
    ) {
        is Success -> {
            if (refreshed.value.userId != session.userId) {
                Error.InvalidResponse
            } else {
                withContext(NonCancellable) {
                    store.write(refreshed.value)
                    credentials = refreshed.value
                }
                refreshed
            }
        }

        is Error -> refreshed
    }

    private suspend fun discard(): SessionResult<Unit> = withContext(NonCancellable) {
        store.clear()
        credentials = null
        activeAccount.value = null
        Success(Unit)
    }

    private suspend inline fun <T> serialized(operation: () -> SessionResult<T>): SessionResult<T> =
        mutex.withLock {
            try {
                operation()
            } catch (_: IOException) {
                Error.Storage
            }
        }
}
