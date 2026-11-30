package com.example.tonight.feature.auth.presentation.recovery

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

internal const val MIN_NEW_PASSWORD_LENGTH = 8

@HiltViewModel
class NewPasswordViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(NewPasswordUiState())
    val uiState: StateFlow<NewPasswordUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<NewPasswordUiEffect>(Channel.CONFLATED)
    val effects = effectChannel.receiveAsFlow()

    fun processCommand(command: NewPasswordUiCommand) {
        when (command) {
            is NewPasswordUiCommand.InputPassword -> {
                _uiState.update { state ->
                    state.copy(
                        password = command.password,
                        passwordError = null,
                        confirmationError = state.confirmationError
                            ?.takeUnless { it == NewPasswordFieldError.MISMATCH }
                    )
                }
            }
            is NewPasswordUiCommand.InputConfirmation -> {
                _uiState.update {
                    it.copy(confirmation = command.confirmation, confirmationError = null)
                }
            }
            NewPasswordUiCommand.Submit -> submit()
        }
    }

    fun resetForm() {
        _uiState.value = NewPasswordUiState()
    }

    private fun submit() {
        val state = _uiState.value
        val passwordError = when {
            state.password.isEmpty() -> NewPasswordFieldError.REQUIRED
            state.password.length < MIN_NEW_PASSWORD_LENGTH -> NewPasswordFieldError.TOO_SHORT
            else -> null
        }
        val confirmationError = when {
            state.confirmation.isEmpty() -> NewPasswordFieldError.REQUIRED
            state.confirmation != state.password -> NewPasswordFieldError.MISMATCH
            else -> null
        }
        _uiState.update {
            it.copy(passwordError = passwordError, confirmationError = confirmationError)
        }
        if (passwordError == null && confirmationError == null) {
            effectChannel.trySend(NewPasswordUiEffect.SaveUnavailable)
        }
    }
}

data class NewPasswordUiState(
    val password: String = "",
    val confirmation: String = "",
    val passwordError: NewPasswordFieldError? = null,
    val confirmationError: NewPasswordFieldError? = null
)

enum class NewPasswordFieldError {
    REQUIRED,
    TOO_SHORT,
    MISMATCH
}

sealed interface NewPasswordUiCommand {
    data class InputPassword(val password: String) : NewPasswordUiCommand
    data class InputConfirmation(val confirmation: String) : NewPasswordUiCommand
    data object Submit : NewPasswordUiCommand
}

enum class NewPasswordUiEffect { SaveUnavailable }
