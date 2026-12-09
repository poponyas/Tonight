package com.example.tonight.feature.auth.presentation.registration.verification

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.model.RegistrationAttempt
import com.example.tonight.feature.auth.domain.result.RegistrationCodeResult
import com.example.tonight.feature.auth.domain.result.RegistrationCodeResult.Error
import com.example.tonight.feature.auth.domain.usecase.ResendRegistrationCodeUseCase
import com.example.tonight.feature.auth.domain.usecase.VerifyRegistrationCodeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

internal const val REGISTRATION_CODE_LENGTH = 6
private const val RESEND_DELAY_MILLIS = 60_000L
private const val CODE_LIFETIME_SECONDS = 600L

@HiltViewModel
class EmailVerificationViewModel @Inject constructor(
    private val verifyRegistrationCodeUseCase: VerifyRegistrationCodeUseCase,
    private val resendRegistrationCodeUseCase: ResendRegistrationCodeUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(EmailVerificationUiState())
    val uiState = _uiState.asStateFlow()
    private val verifiedChannel = Channel<Unit>(Channel.BUFFERED)
    val verified = verifiedChannel.receiveAsFlow()

    private var activeAttempt: RegistrationAttempt? = null
    private var codeExpiresAt: Instant? = null
    private var resendAtMillis = 0L
    private var timer: Job? = null

    fun initialize(attempt: RegistrationAttempt) {
        if (activeAttempt === attempt) return
        activeAttempt = attempt
        resendAtMillis = SystemClock.elapsedRealtime() + attempt.resendAfterSeconds * 1_000L
        codeExpiresAt = attempt.codeExpiresAt
        _uiState.value = EmailVerificationUiState()
        updateTimers(attempt.expiresAt)

        timer?.cancel()
        timer = viewModelScope.launch {
            while (!_uiState.value.restartRequired && !_uiState.value.isVerified) {
                delay(1_000.milliseconds)
                updateTimers(attempt.expiresAt)
            }
        }
    }

    fun processCommand(command: EmailVerificationUiCommand) {
        val attempt = activeAttempt ?: return
        updateTimers(attempt.expiresAt)
        val state = _uiState.value
        if (!state.isIdle) return

        when (command) {
            is EmailVerificationUiCommand.InputCode -> {
                val code = command.input.filter { it in '0'..'9' }.take(REGISTRATION_CODE_LENGTH)
                if (code != state.code) {
                    _uiState.update {
                        it.copy(
                            code = code,
                            codeError = it.codeError?.takeUnless { error -> error == Error.InvalidCode },
                            requestError = null,
                        )
                    }
                }
            }

            EmailVerificationUiCommand.Confirm -> if (state.canConfirm) {
                submit(EmailVerificationRequest.Confirm, attempt) {
                    verifyRegistrationCodeUseCase(attempt.token, state.code)
                }
            }

            EmailVerificationUiCommand.Resend -> if (state.canResend) {
                submit(EmailVerificationRequest.Resend, attempt) {
                    resendRegistrationCodeUseCase(attempt.token)
                }
            }
        }
    }

    private fun submit(
        request: EmailVerificationRequest,
        attempt: RegistrationAttempt,
        execute: suspend () -> RegistrationCodeResult,
    ) {
        _uiState.update { it.copy(request = request, requestError = null) }
        viewModelScope.launch {
            when (val result = execute()) {
                RegistrationCodeResult.Success -> when (request) {
                    EmailVerificationRequest.Confirm -> markVerified()
                    EmailVerificationRequest.Resend -> {
                        codeExpiresAt = minOf(
                            attempt.expiresAt,
                            Instant.now().plusSeconds(CODE_LIFETIME_SECONDS)
                        )
                        startCooldown()
                        _uiState.update { it.copy(code = "", codeError = null, request = null) }
                        updateTimers(attempt.expiresAt)
                    }
                }

                Error.AlreadyVerified -> markVerified()
                is Error -> showError(result)
            }
        }
    }

    private fun markVerified() {
        _uiState.value = EmailVerificationUiState(isVerified = true)
        timer?.cancel()
        verifiedChannel.trySend(Unit)
    }

    private fun showError(error: Error) {
        if (error == Error.TooSoon) startCooldown()
        _uiState.update { state ->
            when (error) {
                Error.InvalidCode, Error.CodeExpired, Error.AttemptsExceeded -> state.copy(codeError = error)
                Error.AttemptExpired, Error.AttemptNotFound, Error.AlreadyCompleted ->
                    state.copy(code = "", attemptError = error)

                else -> state.copy(requestError = error)
            }.copy(request = null)
        }
    }

    private fun startCooldown() {
        resendAtMillis = SystemClock.elapsedRealtime() + RESEND_DELAY_MILLIS
        _uiState.update { it.copy(resendSeconds = (RESEND_DELAY_MILLIS / 1_000).toInt()) }
    }

    private fun updateTimers(attemptExpiresAt: Instant) {
        val now = Instant.now()
        val remaining = (resendAtMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        _uiState.update { state ->
            when {
                state.restartRequired || state.isVerified -> state
                !now.isBefore(attemptExpiresAt) -> state.copy(
                    code = "",
                    attemptError = Error.AttemptExpired
                )

                else -> state.copy(
                    resendSeconds = ((remaining + 999L) / 1_000L).toInt(),
                    codeError = if (now.isBefore(codeExpiresAt)) state.codeError else Error.CodeExpired,
                )
            }
        }
    }
}

data class EmailVerificationUiState(
    val code: String = "",
    val resendSeconds: Int = 0,
    val codeError: Error? = null,
    val requestError: Error? = null,
    val attemptError: Error? = null,
    val request: EmailVerificationRequest? = null,
    val isVerified: Boolean = false,
) {
    val restartRequired: Boolean get() = attemptError != null
    val isIdle: Boolean get() = !restartRequired && !isVerified && request == null
    val canResend: Boolean get() = isIdle && resendSeconds == 0
    val canConfirm: Boolean
        get() = isIdle && code.length == REGISTRATION_CODE_LENGTH && codeError == null
}

enum class EmailVerificationRequest { Confirm, Resend }

sealed interface EmailVerificationUiCommand {
    data class InputCode(val input: String) : EmailVerificationUiCommand
    data object Confirm : EmailVerificationUiCommand
    data object Resend : EmailVerificationUiCommand
}
