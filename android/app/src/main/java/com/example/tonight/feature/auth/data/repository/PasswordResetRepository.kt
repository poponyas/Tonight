
package com.example.tonight.feature.auth.data.repository

import com.example.tonight.core.network.parseErrorCode
import com.example.tonight.feature.auth.data.remote.AuthApi
import com.example.tonight.feature.auth.data.remote.PasswordResetCompleteDto
import com.example.tonight.feature.auth.data.remote.PasswordResetStartDto
import com.example.tonight.feature.auth.domain.repository.PasswordResetRepository
import com.example.tonight.feature.auth.domain.repository.ResetResult
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import retrofit2.Response

class PasswordResetRepositoryImpl @Inject constructor(
    private val api: AuthApi,
) : PasswordResetRepository {
    override suspend fun start(email: String): ResetResult = request(expectedStatus = 202) {
        api.startPasswordReset(PasswordResetStartDto(email))
    }

    override suspend fun complete(email: String, code: String, password: String): ResetResult =
        request(expectedStatus = 204) {
            api.completePasswordReset(PasswordResetCompleteDto(email, code, password))
        }

    private suspend fun request(expectedStatus: Int, call: suspend () -> Response<*>): ResetResult =
        try {
            val response = call()
            when (response.code()) {
                expectedStatus -> ResetResult.Success
                in 500..599 -> {
                    response.errorBody()?.close()
                    ResetResult.Server
                }
                else -> response.errorBody().use { body ->
                    when (parseErrorCode(body?.string())) {
                        "invalid_email" -> ResetResult.InvalidEmail
                        "invalid_password" -> ResetResult.InvalidPassword
                        "invalid_password_reset" -> ResetResult.InvalidCode
                        else -> ResetResult.InvalidRequest
                    }
                }
            }
        } catch (_: SerializationException) {
            ResetResult.InvalidRequest
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            ResetResult.Connection
        }
}
