package com.example.tonight.feature.auth.presentation.recovery

import android.util.Patterns
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class ForgotPasswordViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<ForgotPasswordUiEffect>(Channel.CONFLATED)
    val effects = effectChannel.receiveAsFlow()

    fun processCommand(command: ForgotPasswordUiCommand) {
        when (command) {
            is ForgotPasswordUiCommand.InputEmail -> {
                _uiState.update { it.copy(email = command.email, emailError = null) }
            }
            ForgotPasswordUiCommand.Submit -> submit()
        }
    }

    fun resetForm() {
        _uiState.value = ForgotPasswordUiState()
    }

    private fun submit() {
        val email = _uiState.value.email.trim()
        val error = when {
            email.isEmpty() -> ForgotPasswordEmailError.REQUIRED
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> ForgotPasswordEmailError.INVALID_FORMAT
            else -> null
        }
        _uiState.update { it.copy(emailError = error) }
        if (error == null) {
            effectChannel.trySend(ForgotPasswordUiEffect.SendCodeUnavailable)
        }
    }
}

data class ForgotPasswordUiState(
    val email: String = "",
    val emailError: ForgotPasswordEmailError? = null
)

enum class ForgotPasswordEmailError {
    REQUIRED,
    INVALID_FORMAT
}

sealed interface ForgotPasswordUiCommand {
    data class InputEmail(val email: String) : ForgotPasswordUiCommand
    data object Submit : ForgotPasswordUiCommand
}

enum class ForgotPasswordUiEffect { SendCodeUnavailable }
