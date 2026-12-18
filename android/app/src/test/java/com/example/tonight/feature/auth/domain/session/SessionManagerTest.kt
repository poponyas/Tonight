package com.example.tonight.feature.auth.domain.session

import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.model.CurrentSession
import com.example.tonight.feature.auth.domain.repository.SessionRepository
import com.example.tonight.feature.auth.domain.result.SessionResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.UUID

class SessionManagerTest {
    private val userId = UUID.randomUUID()
    private val renewed = session("new", Instant.now().plusSeconds(900))
    private var refresh: suspend () -> SessionResult<AuthSession> = { SessionResult.Success(renewed) }
    private var fetchSession: suspend (String) -> SessionResult<CurrentSession> = { error("Unexpected session check") }
    private var refreshCalls = 0
    private var logoutResult: SessionResult<Unit> = SessionResult.Success(Unit)

    private val store = object : AuthSessionStore {
        var saved: AuthSession? = null

        override suspend fun read() = saved
        override suspend fun write(session: AuthSession) {
            saved = session
        }

        override suspend fun clear() {
            saved = null
        }
    }

    private val manager = SessionManager(
        repository = object : SessionRepository {
            override suspend fun refresh(refreshToken: String): SessionResult<AuthSession> {
                assertEquals("refresh-old", refreshToken)
                refreshCalls++
                return refresh()
            }

            override suspend fun login(email: String, password: String): SessionResult<AuthSession> =
                error("Unexpected login")

            override suspend fun currentSession(accessToken: String): SessionResult<CurrentSession> =
                fetchSession(accessToken)

            override suspend fun logout(accessToken: String): SessionResult<Unit> =
                logoutResult
        },
        store = store,
        onboarding = object : OnboardingProgressStore {
            override suspend fun isComplete(userId: UUID) = true
            override suspend fun markComplete(userId: UUID) = Unit
        },
    )

    @Test
    fun clearsLocalSessionWhenLogoutRequestCannotReachServer() = runTest {
        manager.establish(session("old", Instant.now().plusSeconds(900)))
        logoutResult = SessionResult.Error.Connection

        assertEquals(SessionResult.Success(Unit), manager.logout())
        assertNull(manager.account.value)
        assertNull(store.saved)
    }

    @Test
    fun returnsValidTokenWithoutRefreshing() = runTest {
        manager.establish(session("old", Instant.now().plusSeconds(900)))

        assertEquals("old", manager.currentAccessToken())
        assertEquals(0, refreshCalls)
    }

    @Test
    fun readsAdminAccessAgainWhenRoleChangesInTheSameSession() = runTest {
        manager.establish(session("old", Instant.now().plusSeconds(900)))
        val current = CurrentSession(userId, UUID.randomUUID())
        var serverSession = current
        fetchSession = { token ->
            assertEquals("old", token)
            SessionResult.Success(serverSession)
        }

        assertFalse(manager.hasAdminAccess(userId))
        serverSession = current.copy(isAdmin = true)
        assertTrue(manager.hasAdminAccess(userId))
        assertFalse(manager.hasAdminAccess(UUID.randomUUID()))
        serverSession = current
        assertFalse(manager.hasAdminAccess(userId))
        assertEquals(0, refreshCalls)
    }

    @Test
    fun canceledFirstCallerDoesNotLoseTokensDuringConcurrentRefresh() = runTest {
        manager.establish(session("old", Instant.EPOCH))
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        refresh = {
            started.complete(Unit)
            finish.await()
            SessionResult.Success(renewed)
        }

        val firstRequest = async { manager.currentAccessToken() }
        started.await()
        val secondRequest = async { manager.currentAccessToken() }
        firstRequest.cancel()
        finish.complete(Unit)

        assertEquals("new", secondRequest.await())
        assertEquals("refresh-new", store.saved?.refreshToken)
        assertEquals(1, refreshCalls)
    }

    @Test
    fun transientRefreshFailureKeepsSessionForNextAttempt() = runTest {
        manager.establish(session("old", Instant.EPOCH))
        refresh = { SessionResult.Error.Connection }

        assertNull(manager.currentAccessToken())
        assertNotNull(manager.account.value)
        assertEquals("refresh-old", store.saved?.refreshToken)

        refresh = { SessionResult.Success(renewed) }
        assertEquals("new", manager.currentAccessToken())
        assertEquals(2, refreshCalls)
    }

    @Test
    fun rejectedRefreshClearsSession() = runTest {
        manager.establish(session("old", Instant.EPOCH))
        refresh = { SessionResult.Error.Unauthorized }

        assertNull(manager.currentAccessToken())
        assertNull(manager.account.value)
        assertNull(store.saved)
    }

    @Test
    fun retriesOnceWhenServerRejectsApparentlyValidToken() = runTest {
        manager.establish(session("old", Instant.now().plusSeconds(900)))
        val attempts = mutableListOf<String>()

        val result = manager.requestWithAccessToken(unauthorized = 401, onFailure = { error("Unexpected session failure: $it") }) { token ->
            attempts += token
            if (token == "new") 200 else 401
        }

        assertEquals(200, result)
        assertEquals(listOf("old", "new"), attempts)
        assertEquals(1, refreshCalls)
    }

    private fun session(token: String, expiresAt: Instant) = AuthSession(
        userId = userId,
        accessToken = token,
        accessTokenExpiresAt = expiresAt,
        refreshToken = "refresh-$token",
        refreshTokenExpiresAt = Instant.now().plusSeconds(86_400),
    )
}
