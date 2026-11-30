package com.example.tonight.feature.auth.presentation.login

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
class LoginViewModel @Inject constructor(

) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()
    private val effectChannel = Channel<LoginUiEffect>(Channel.CONFLATED)
    val effects = effectChannel.receiveAsFlow()

    fun processCommand(command: LoginUiCommand) {
        when (command) {
            is LoginUiCommand.InputEmail -> {
                _uiState.update {
                    it.copy(email = command.email, emailError = null)
                }
            }
            is LoginUiCommand.InputPassword -> {
                _uiState.update {
                    it.copy(password = command.password, passwordError = false)
                }
            }
            LoginUiCommand.Submit -> submit()
        }
    }

    private fun submit() {
        val current = _uiState.value
        val email = current.email.trim()
        val emailError = when {
            email.isEmpty() -> LoginEmailError.REQUIRED
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> LoginEmailError.INVALID_FORMAT
            else -> null
        }
        val passwordError = current.password.isEmpty()
        _uiState.update { it.copy(emailError = emailError, passwordError = passwordError) }

        if (emailError != null || passwordError) return

        effectChannel.trySend(LoginUiEffect.LoginUnavailable)
    }
}

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: LoginEmailError? = null,
    val passwordError: Boolean = false
)

enum class LoginEmailError {
    REQUIRED,
    INVALID_FORMAT
}

enum class LoginUiEffect { LoginUnavailable }

sealed interface LoginUiCommand {
    data class InputEmail(val email: String) : LoginUiCommand
    data class InputPassword(val password: String) : LoginUiCommand
    data object Submit : LoginUiCommand
}
