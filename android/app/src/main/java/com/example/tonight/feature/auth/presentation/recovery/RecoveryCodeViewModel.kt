package com.example.tonight.feature.auth.presentation.recovery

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

private const val RECOVERY_CODE_LENGTH = 4
private const val RESEND_DELAY_SECONDS = 60
private const val CODE_LIFETIME_SECONDS = 600

@HiltViewModel
class RecoveryCodeViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(RecoveryCodeUiState())
    val uiState = _uiState.asStateFlow()
    private val effectChannel = Channel<RecoveryCodeUiEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()
    private var timer: Job? = null

    init {
        onCodeSent()
    }

    fun processCommand(command: RecoveryCodeUiCommand) {
        val state = _uiState.value
        when (command) {
            is RecoveryCodeUiCommand.InputCode -> updateCode(command.input)
            RecoveryCodeUiCommand.Confirm -> {
                if (state.canConfirm) {
                    effectChannel.trySend(RecoveryCodeUiEffect.ConfirmUnavailable)
                }
            }
            RecoveryCodeUiCommand.Resend -> {
                if (state.resendSeconds == 0) {
                    effectChannel.trySend(RecoveryCodeUiEffect.ResendUnavailable)
                }
            }
        }
    }

    private fun updateCode(input: String) {
        val code = input.filter { it in '0'..'9' }.take(RECOVERY_CODE_LENGTH)
        _uiState.update { state ->
            if (state.code == code) {
                state
            } else {
                state.copy(code = code, codeError = state.codeError?.takeIf { it == RecoveryCodeError.EXPIRED })
            }
        }
    }

    fun onCodeRejected(submittedCode: String) {
        _uiState.update { state ->
            if (state.code == submittedCode && state.codeError != RecoveryCodeError.EXPIRED) {
                state.copy(codeError = RecoveryCodeError.INVALID)
            } else {
                state
            }
        }
    }

    fun onCodeSent() {
        timer?.cancel()
        val sentAt = SystemClock.elapsedRealtime()
        _uiState.value = RecoveryCodeUiState()
        timer = viewModelScope.launch {
            while (true) {
                val elapsedSeconds = (SystemClock.elapsedRealtime() - sentAt) / 1_000
                val expired = elapsedSeconds >= CODE_LIFETIME_SECONDS
                _uiState.update { state ->
                    state.copy(
                        resendSeconds = (RESEND_DELAY_SECONDS - elapsedSeconds).coerceAtLeast(0).toInt(),
                        codeError = if (expired) RecoveryCodeError.EXPIRED else state.codeError
                    )
                }
                if (expired) break
                delay(1_000)
            }
        }
    }
}

data class RecoveryCodeUiState(
    val code: String = "",
    val resendSeconds: Int = RESEND_DELAY_SECONDS,
    val codeError: RecoveryCodeError? = null
) {
    val canConfirm: Boolean
        get() = code.length == RECOVERY_CODE_LENGTH && codeError != RecoveryCodeError.EXPIRED
}

enum class RecoveryCodeError {
    INVALID,
    EXPIRED
}

sealed interface RecoveryCodeUiCommand {
    data class InputCode(val input: String) : RecoveryCodeUiCommand
    data object Confirm : RecoveryCodeUiCommand
    data object Resend : RecoveryCodeUiCommand
}

enum class RecoveryCodeUiEffect {
    ConfirmUnavailable,
    ResendUnavailable
}
