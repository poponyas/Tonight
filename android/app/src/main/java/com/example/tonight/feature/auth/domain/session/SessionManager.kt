package com.example.tonight.feature.auth.domain.session

import com.example.tonight.feature.auth.domain.model.AuthSession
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

    suspend fun currentAccessToken(): String? = mutex.withLock {
        credentials?.accessToken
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
