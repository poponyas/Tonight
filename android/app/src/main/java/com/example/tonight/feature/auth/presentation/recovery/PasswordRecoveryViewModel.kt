
package com.example.tonight.feature.auth.presentation.recovery

import android.os.Bundle
import android.os.SystemClock
import android.util.Patterns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.repository.ResetResult
import com.example.tonight.feature.auth.domain.usecase.CompletePasswordResetUseCase
import com.example.tonight.feature.auth.domain.usecase.StartPasswordResetUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal const val RECOVERY_CODE_LENGTH = 6
internal const val MIN_NEW_PASSWORD_LENGTH = 8
private const val RESEND_DELAY_MS = 60_000L
private const val RESUME_WINDOW_MS = 600_000L
private const val REQUEST_TIMES = "recoveryRequestTimes"

@HiltViewModel
class PasswordRecoveryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val startPasswordReset: StartPasswordResetUseCase,
    private val completePasswordReset: CompletePasswordResetUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PasswordRecoveryUiState())
    internal val uiState = _uiState.asStateFlow()
    private val formChannel = Channel<String>(Channel.CONFLATED)
    internal val openForm = formChannel.receiveAsFlow()
    private val savedChannel = Channel<Unit>(Channel.CONFLATED)
    internal val passwordSaved = savedChannel.receiveAsFlow()
    private var formEmail: String? = null
    private var countdown: Job? = null

    internal fun onEmailChanged(email: String) {
        if (!_uiState.value.isBusy) {
            _uiState.update { it.copy(email = email, emailError = null, requestError = null) }
        }
    }

    internal fun requestCode() {
        val state = _uiState.value
        if (state.isBusy) return
        val email = state.email.trim().lowercase(Locale.ROOT)
        val error = when {
            email.isEmpty() -> RecoveryFieldError.Required
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> RecoveryFieldError.Invalid
            else -> null
        }
        _uiState.update { it.copy(emailError = error, requestError = null) }
        if (error != null) return

        if (requestAge(email) in 0 until RESUME_WINDOW_MS) {
            formChannel.trySend(email)
        } else {
            sendCode(email, navigateToForm = true)
        }
    }

    internal fun showResetForm(email: String) {
        if (formEmail == email) return
        formEmail = email
        _uiState.value = PasswordRecoveryUiState(email = email, resendSeconds = resendSeconds(email))
        updateCountdown(email)
    }

    internal fun leaveResetForm() {
        formEmail = null
        countdown?.cancel()
        _uiState.value = PasswordRecoveryUiState(email = _uiState.value.email)
    }

    internal fun resendCode(email: String) {
        if (_uiState.value.isBusy || resendSeconds(email) > 0) return
        sendCode(email, navigateToForm = false)
    }

    private fun sendCode(email: String, navigateToForm: Boolean) {
        _uiState.update { it.copy(isSending = true, requestError = null, codeRequestedAgain = false) }
        viewModelScope.launch {
            val result = startPasswordReset(email)
            if (result == ResetResult.Success) {
                recordRequest(email)
                if (navigateToForm) {
                    _uiState.update { it.copy(isSending = false) }
                    formChannel.send(email)
                } else {
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            code = "",
                            codeError = null,
                            resendSeconds = resendSeconds(email),
                            codeRequestedAgain = true,
                        )
                    }
                    updateCountdown(email)
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSending = false,
                        emailError = if (navigateToForm && result == ResetResult.InvalidEmail) {
                            RecoveryFieldError.Invalid
                        } else {
                            null
                        },
                        requestError = result,
                    )
                }
            }
        }
    }

    internal fun onCodeChanged(input: String) {
        val code = input.filter { it in '0'..'9' }.take(RECOVERY_CODE_LENGTH)
        _uiState.update {
            if (it.isBusy || it.code == code) it else it.copy(code = code, codeError = null, requestError = null)
        }
    }

    internal fun onPasswordChanged(password: String) {
        _uiState.update {
            if (it.isBusy) it else it.copy(
                password = password,
                passwordError = null,
                confirmationError = it.confirmationError?.takeUnless { error -> error == RecoveryFieldError.Mismatch },
                requestError = null,
            )
        }
    }

    internal fun onConfirmationChanged(confirmation: String) {
        _uiState.update {
            if (it.isBusy) it else it.copy(confirmation = confirmation, confirmationError = null, requestError = null)
        }
    }

    internal fun savePassword(email: String) {
        val state = _uiState.value
        if (state.isBusy) return
        val codeError = if (state.code.length != RECOVERY_CODE_LENGTH) {
            RecoveryFieldError.Required
        } else {
            state.codeError?.takeIf { it == RecoveryFieldError.Invalid }
        }
        val passwordError = when {
            state.password.isEmpty() -> RecoveryFieldError.Required
            state.password.codePointCount(0, state.password.length) < MIN_NEW_PASSWORD_LENGTH -> RecoveryFieldError.TooShort
            else -> null
        }
        val confirmationError = when {
            state.confirmation.isEmpty() -> RecoveryFieldError.Required
            state.confirmation != state.password -> RecoveryFieldError.Mismatch
            else -> null
        }
        _uiState.update {
            it.copy(
                codeError = codeError,
                passwordError = passwordError,
                confirmationError = confirmationError,
                requestError = null,
            )
        }
        if (codeError != null || passwordError != null || confirmationError != null) return

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = completePasswordReset(email, state.code, state.password)) {
                ResetResult.Success -> {
                    leaveResetForm()
                    savedChannel.send(Unit)
                }
                ResetResult.InvalidCode -> _uiState.update {
                    it.copy(isSaving = false, codeError = RecoveryFieldError.Invalid)
                }
                ResetResult.InvalidPassword -> _uiState.update {
                    it.copy(isSaving = false, passwordError = RecoveryFieldError.Invalid)
                }
                else -> _uiState.update { it.copy(isSaving = false, requestError = result) }
            }
        }
    }

    private fun requestAge(email: String): Long {
        val times = savedStateHandle.get<Bundle>(REQUEST_TIMES) ?: return Long.MAX_VALUE
        if (!times.containsKey(email)) return Long.MAX_VALUE
        return SystemClock.elapsedRealtime() - times.getLong(email)
    }

    private fun recordRequest(email: String) {
        val times = Bundle()
        val now = SystemClock.elapsedRealtime()
        val previous = savedStateHandle.get<Bundle>(REQUEST_TIMES)
        previous?.keySet()?.forEach { address ->
            val requestedAt = previous.getLong(address)
            if (now - requestedAt in 0 until RESUME_WINDOW_MS) times.putLong(address, requestedAt)
        }
        times.putLong(email, now)
        savedStateHandle[REQUEST_TIMES] = times
    }

    private fun resendSeconds(email: String): Int {
        val age = requestAge(email)
        return if (age in 0 until RESEND_DELAY_MS) ((RESEND_DELAY_MS - age + 999) / 1000).toInt() else 0
    }

    private fun updateCountdown(email: String) {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            while (true) {
                val seconds = resendSeconds(email)
                _uiState.update { it.copy(resendSeconds = seconds) }
                if (seconds == 0) break
                delay(1_000)
            }
        }
    }
}

internal data class PasswordRecoveryUiState(
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val confirmation: String = "",
    val resendSeconds: Int = 0,
    val isSending: Boolean = false,
    val isSaving: Boolean = false,
    val codeRequestedAgain: Boolean = false,
    val emailError: RecoveryFieldError? = null,
    val codeError: RecoveryFieldError? = null,
    val passwordError: RecoveryFieldError? = null,
    val confirmationError: RecoveryFieldError? = null,
    val requestError: ResetResult? = null,
) {
    val isBusy: Boolean get() = isSending || isSaving
}

internal enum class RecoveryFieldError { Required, Invalid, TooShort, Mismatch }
