package com.example.tonight.feature.auth.presentation.verification

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val EMAIL_CODE_LENGTH = 4
private const val RESEND_DELAY_SECONDS = 60
private const val CODE_LIFETIME_SECONDS = 600

@HiltViewModel
class EmailVerificationViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(EmailVerificationUiState())
    val uiState = _uiState.asStateFlow()
    private val effectChannel = Channel<EmailVerificationUiEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()
    private var timer: Job? = null

    init {
        onCodeSent()
    }

    fun processCommand(command: EmailVerificationUiCommand) {
        val state = _uiState.value
        when (command) {
            is EmailVerificationUiCommand.InputCode -> updateCode(command.input)
            EmailVerificationUiCommand.Confirm -> {
                if (state.canConfirm) {
                    effectChannel.trySend(EmailVerificationUiEffect.ConfirmUnavailable)
                }
            }
            EmailVerificationUiCommand.Resend -> {
                if (state.resendSeconds == 0) {
                    effectChannel.trySend(EmailVerificationUiEffect.ResendUnavailable)
                }
            }
        }
    }

    private fun updateCode(input: String) {
        val code = input.filter { it in '0'..'9' }.take(EMAIL_CODE_LENGTH)
        _uiState.update { state ->
            if (state.code == code) {
                state
            } else {
                state.copy(code = code, codeError = state.codeError?.takeIf { it == EmailCodeError.EXPIRED })
            }
        }
    }

    fun onCodeRejected(submittedCode: String) {
        _uiState.update { state ->
            if (state.code == submittedCode && state.codeError != EmailCodeError.EXPIRED) {
                state.copy(codeError = EmailCodeError.INVALID)
            } else {
                state
            }
        }
    }

    fun onCodeSent() {
        timer?.cancel()
        val sentAt = SystemClock.elapsedRealtime()
        _uiState.value = EmailVerificationUiState()
        timer = viewModelScope.launch {
            while (true) {
                val elapsedSeconds = (SystemClock.elapsedRealtime() - sentAt) / 1_000
                val expired = elapsedSeconds >= CODE_LIFETIME_SECONDS
                _uiState.update { state ->
                    state.copy(
                        resendSeconds = (RESEND_DELAY_SECONDS - elapsedSeconds).coerceAtLeast(0).toInt(),
                        codeError = if (expired) EmailCodeError.EXPIRED else state.codeError
                    )
                }
                if (expired) break
                delay(1_000)
            }
        }
    }
}

data class EmailVerificationUiState(
    val code: String = "",
    val resendSeconds: Int = RESEND_DELAY_SECONDS,
    val codeError: EmailCodeError? = null
) {
    val canConfirm: Boolean
        get() = code.length == EMAIL_CODE_LENGTH && codeError != EmailCodeError.EXPIRED
}

enum class EmailCodeError {
    INVALID,
    EXPIRED
}

sealed interface EmailVerificationUiCommand {
    data class InputCode(val input: String) : EmailVerificationUiCommand
    data object Confirm : EmailVerificationUiCommand
    data object Resend : EmailVerificationUiCommand
}

enum class EmailVerificationUiEffect {
    ConfirmUnavailable,
    ResendUnavailable
}
