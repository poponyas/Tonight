package com.example.tonight.feature.auth.data.repository

import com.example.tonight.feature.auth.data.remote.AuthApi
import com.example.tonight.feature.auth.data.mapper.toCurrentSession
import com.example.tonight.feature.auth.data.mapper.toRegistrationAttempt
import com.example.tonight.feature.auth.data.mapper.toSession
import com.example.tonight.feature.auth.data.remote.CompleteRegistrationRequestDto
import com.example.tonight.feature.auth.data.remote.LoginRequestDto
import com.example.tonight.feature.auth.data.remote.RefreshTokenRequestDto
import com.example.tonight.feature.auth.data.remote.ResendCodeRequestDto
import com.example.tonight.feature.auth.data.remote.StartRegistrationRequestDto
import com.example.tonight.feature.auth.data.remote.VerifyCodeRequestDto
import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.model.CurrentSession
import com.example.tonight.feature.auth.domain.repository.RegistrationRepository
import com.example.tonight.feature.auth.domain.repository.SessionRepository
import com.example.tonight.feature.auth.domain.result.CompleteRegistrationResult
import com.example.tonight.feature.auth.domain.result.RegistrationCodeResult
import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.result.StartRegistrationResult
import com.example.tonight.feature.auth.domain.result.StartRegistrationResult.Error
import dagger.Lazy
import java.io.IOException
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.Response
import com.example.tonight.feature.auth.domain.result.CompleteRegistrationResult.Error as CompletionError
import com.example.tonight.feature.auth.domain.result.RegistrationCodeResult.Error as CodeError
import com.example.tonight.feature.auth.domain.result.SessionResult.Error as SessionError

class AuthRepositoryImpl @Inject constructor(
    private val lazyApi: Lazy<AuthApi>
) : RegistrationRepository, SessionRepository {
    private val api: AuthApi get() = lazyApi.get()

    override suspend fun startRegistration(
        email: String,
        password: String
    ): StartRegistrationResult {
        try {
            val response = api.startRegistration(StartRegistrationRequestDto(email, password))
            if (response.code() != 201) {
                return response.errorBody().use { body ->
                    when (response.code()) {
                        400, 413 -> Error.InvalidRequest
                        409 -> Error.EmailExists
                        422 -> when (goErrorCode(body?.string())) {
                            "invalid_email" -> Error.InvalidEmail
                            "invalid_password" -> Error.InvalidPassword
                            else -> Error.InvalidResponse
                        }

                        429 -> Error.TooSoon
                        in 500..599 -> Error.Server
                        else -> Error.InvalidResponse
                    }
                }
            }
            val body = response.body() ?: return Error.InvalidResponse
            if (body.registrationToken.isBlank() || body.resendAfterSeconds < 0) {
                return Error.InvalidResponse
            }
            return StartRegistrationResult.Success(
                body.toRegistrationAttempt(email),
            )
        } catch (_: IllegalArgumentException) {
            return Error.InvalidResponse
        } catch (_: DateTimeParseException) {
            return Error.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            return Error.Connection
        }
    }

    override suspend fun verifyRegistrationCode(
        token: String,
        code: String
    ): RegistrationCodeResult =
        registrationCodeRequest { api.verifyRegistrationCode(VerifyCodeRequestDto(token, code)) }

    override suspend fun resendRegistrationCode(token: String): RegistrationCodeResult =
        registrationCodeRequest { api.resendRegistrationCode(ResendCodeRequestDto(token)) }

    override suspend fun completeRegistration(
        token: String,
        displayName: String,
        cityId: Long,
        interestIds: List<Long>,
    ): CompleteRegistrationResult<AuthSession> {
        try {
            val response = api.completeRegistration(
                CompleteRegistrationRequestDto(
                    token,
                    displayName,
                    cityId,
                    interestIds
                )
            )
            if (response.code() != 200) {
                return response.errorBody().use { body ->
                    when (response.code()) {
                        400, 413 -> CompletionError.InvalidRequest
                        404 -> CompletionError.AttemptNotFound
                        409 -> when (goErrorCode(body?.string())) {
                            "email_exists" -> CompletionError.EmailExists
                            "registration_completed" -> CompletionError.AlreadyCompleted
                            else -> CompletionError.InvalidResponse
                        }

                        410 -> CompletionError.AttemptExpired
                        422 -> CompletionError.InvalidCity
                        in 500..599 -> CompletionError.Server
                        else -> CompletionError.InvalidResponse
                    }
                }
            }
            val body = response.body() ?: return CompletionError.InvalidResponse
            return CompleteRegistrationResult.Success(body.toSession())
        } catch (_: IllegalArgumentException) {
            return CompletionError.InvalidResponse
        } catch (_: DateTimeParseException) {
            return CompletionError.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            return CompletionError.Connection
        }
    }

    override suspend fun login(email: String, password: String): SessionResult<AuthSession> =
        sessionRequest { api.login(LoginRequestDto(email, password)).withBody { it.toSession() } }
            .let { if (it == SessionError.Unauthorized) SessionError.InvalidCredentials else it }

    override suspend fun currentSession(accessToken: String): SessionResult<CurrentSession> =
        sessionRequest {
            api.currentSession("Bearer $accessToken").withBody {
                it.toCurrentSession()
            }
        }

    override suspend fun refresh(refreshToken: String): SessionResult<AuthSession> =
        sessionRequest {
            api.refresh(RefreshTokenRequestDto(refreshToken)).withBody { it.toSession() }
        }

    override suspend fun logout(accessToken: String): SessionResult<Unit> = sessionRequest {
        val response = api.logout("Bearer $accessToken")
        if (response.code() == 204) SessionResult.Success(Unit) else response.sessionError()
    }

    private inline fun <T, R> Response<T>.withBody(map: (T) -> R): SessionResult<R> {
        if (code() != 200) return sessionError()
        val body = body() ?: return SessionError.InvalidResponse
        return SessionResult.Success(map(body))
    }

    private fun Response<*>.sessionError(): SessionError = errorBody().use { body ->
        when (code()) {
            400, 413 -> SessionError.InvalidRequest
            401 -> SessionError.Unauthorized
            422 -> if (goErrorCode(body?.string()) == "invalid_email") SessionError.InvalidEmail else SessionError.InvalidResponse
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

    private suspend fun registrationCodeRequest(call: suspend () -> Response<Unit>): RegistrationCodeResult {
        try {
            val response = call()
            return response.errorBody().use { body ->
                when (response.code()) {
                    204 -> RegistrationCodeResult.Success
                    400, 413 -> CodeError.InvalidRequest
                    404 -> CodeError.AttemptNotFound
                    in 500..599 -> CodeError.Server
                    409, 410, 422, 429 -> codeError(response.code(), goErrorCode(body?.string()))
                    else -> CodeError.InvalidResponse
                }
            }
        } catch (_: IllegalArgumentException) {
            return CodeError.InvalidResponse
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            return CodeError.Connection
        }
    }

    private fun codeError(status: Int, code: String?): CodeError = when (status) {
        409 -> when (code) {
            "registration_already_verified" -> CodeError.AlreadyVerified
            "registration_completed" -> CodeError.AlreadyCompleted
            else -> CodeError.InvalidResponse
        }

        410 -> when (code) {
            "code_expired" -> CodeError.CodeExpired
            "registration_expired" -> CodeError.AttemptExpired
            else -> CodeError.InvalidResponse
        }

        422 -> if (code == "invalid_code") CodeError.InvalidCode else CodeError.InvalidResponse
        429 -> when (code) {
            "code_attempts_exceeded" -> CodeError.AttemptsExceeded
            "code_send_too_soon" -> CodeError.TooSoon
            else -> CodeError.InvalidResponse
        }

        else -> CodeError.InvalidResponse
    }

    private fun goErrorCode(body: String?): String? {
        if (body == null) return null
        val payload = Json.parseToJsonElement(body) as? JsonObject
        return (payload?.get("error") as? JsonPrimitive)?.content
    }
}

