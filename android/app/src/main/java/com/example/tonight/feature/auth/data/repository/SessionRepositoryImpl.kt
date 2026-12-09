package com.example.tonight.feature.auth.data.repository

import com.example.tonight.core.network.parseErrorCode
import com.example.tonight.feature.auth.data.mapper.toCurrentSession
import com.example.tonight.feature.auth.data.mapper.toSession
import com.example.tonight.feature.auth.data.remote.AuthApi
import com.example.tonight.feature.auth.data.remote.LoginRequestDto
import com.example.tonight.feature.auth.data.remote.RefreshTokenRequestDto
import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.model.CurrentSession
import com.example.tonight.feature.auth.domain.repository.SessionRepository
import com.example.tonight.feature.auth.domain.result.SessionResult
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import retrofit2.Response
import java.io.IOException
import java.time.format.DateTimeParseException
import javax.inject.Inject
import com.example.tonight.feature.auth.domain.result.SessionResult.Error as SessionError

class SessionRepositoryImpl @Inject constructor(
    private val authApi: AuthApi
) : SessionRepository {

    override suspend fun login(
        email: String,
        password: String
    ): SessionResult<AuthSession> =
        sessionRequest {
            authApi.login(LoginRequestDto(email, password))
                .withBody { it.toSession() }
        }.let {
            if (it == SessionError.Unauthorized)
                SessionError.InvalidCredentials
            else it
        }

    override suspend fun currentSession(accessToken: String): SessionResult<CurrentSession> =
        sessionRequest {
            authApi.currentSession("Bearer $accessToken").withBody {
                it.toCurrentSession()
            }
        }

    override suspend fun refresh(refreshToken: String): SessionResult<AuthSession> =
        sessionRequest {
            authApi.refresh(RefreshTokenRequestDto(refreshToken)).withBody { it.toSession() }
        }

    override suspend fun logout(accessToken: String): SessionResult<Unit> = sessionRequest {
        val response = authApi.logout("Bearer $accessToken")
        if (response.code() == 204) SessionResult.Success(Unit) else response.sessionError()
    }

    private inline fun <T, R> Response<T>.withBody(map: (T) -> R): SessionResult<R> {
        if (code() != 200)
            return sessionError()
        val body = body()
            ?: return SessionError.InvalidResponse
        return SessionResult.Success(map(body))
    }

    private fun Response<*>.sessionError(): SessionError =
        errorBody().use { body ->
            when (code()) {
                400, 413 -> SessionError.InvalidRequest

                401 -> SessionError.Unauthorized

                422 -> if (parseErrorCode(body?.string()) == "invalid_email")
                    SessionError.InvalidEmail
                else
                    SessionError.InvalidResponse

                in 500..599 -> SessionError.Server

                else -> SessionError.InvalidResponse
            }
        }

    private suspend inline fun <T> sessionRequest(call: () -> SessionResult<T>): SessionResult<T> =
        try {
            call()
        } catch (_: IllegalArgumentException) {
            SessionError.InvalidResponse
        } catch (_: DateTimeParseException) {
            SessionError.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            SessionError.Connection
        }
}
