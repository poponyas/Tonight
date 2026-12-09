package com.example.tonight.feature.auth.presentation.login

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.result.SessionResult.Error
import com.example.tonight.feature.auth.domain.usecase.LoginUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun processCommand(command: LoginUiCommand) {
        if (_uiState.value.isSubmitting) return

        when (command) {
            is LoginUiCommand.InputEmail -> {
                _uiState.update {
                    it.copy(
                        email = command.email,
                        emailError = null,
                        submissionError = null
                    )
                }
            }

            is LoginUiCommand.InputPassword -> {
                _uiState.update {
                    it.copy(
                        password = command.password,
                        passwordError = false,
                        submissionError = null
                    )
                }
            }

            LoginUiCommand.Submit -> submit()

            LoginUiCommand.ResetForm -> _uiState.value = LoginUiState()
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
        _uiState.update {
            it.copy(
                emailError = emailError,
                passwordError = passwordError,
                submissionError = null,
                isSubmitting = emailError == null && !passwordError,
            )
        }

        if (emailError != null || passwordError) return

        viewModelScope.launch {
            when (val result = loginUseCase(email, current.password)) {
                is SessionResult.Success -> {
                    _uiState.value = LoginUiState()
                }

                Error.InvalidEmail -> _uiState.update {
                    it.copy(isSubmitting = false, emailError = LoginEmailError.INVALID_FORMAT)
                }

                is Error -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submissionError = result
                    )
                }
            }
        }
    }
}

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: LoginEmailError? = null,
    val passwordError: Boolean = false,
    val isSubmitting: Boolean = false,
    val submissionError: Error? = null,
)

enum class LoginEmailError {
    REQUIRED,
    INVALID_FORMAT
}

sealed interface LoginUiCommand {
    data class InputEmail(val email: String) : LoginUiCommand
    data class InputPassword(val password: String) : LoginUiCommand
    data object Submit : LoginUiCommand
    data object ResetForm : LoginUiCommand
}
