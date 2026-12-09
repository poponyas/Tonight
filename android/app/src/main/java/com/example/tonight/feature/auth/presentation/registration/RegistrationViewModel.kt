package com.example.tonight.feature.auth.presentation.registration

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.model.RegistrationAttempt
import com.example.tonight.feature.auth.domain.result.StartRegistrationResult
import com.example.tonight.feature.auth.domain.result.StartRegistrationResult.Error
import com.example.tonight.feature.auth.domain.usecase.StartRegistrationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegistrationViewModel @Inject constructor(
    private val startRegistrationUseCase: StartRegistrationUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegistrationUiState())
    val uiState: StateFlow<RegistrationUiState> = _uiState.asStateFlow()

    private val _attempt = MutableStateFlow<RegistrationAttempt?>(null)
    val attempt = _attempt.asStateFlow()

    private val effectChannel = Channel<RegistrationUiEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    fun processCommand(command: RegistrationUiCommand) {
        if (_uiState.value.isSubmitting) return

        when (command) {
            is RegistrationUiCommand.InputEmail -> {
                _uiState.update {
                    it.copy(
                        email = command.email,
                        emailError = null,
                        submissionError = null
                    )
                }
            }

            is RegistrationUiCommand.InputFirstPassword -> {
                _uiState.update {
                    it.copy(
                        passwordFirst = command.password,
                        passwordFirstError = null,
                        passwordSecondError = null,
                        submissionError = null,
                    )
                }
            }

            is RegistrationUiCommand.InputSecondPassword -> {
                _uiState.update {
                    it.copy(
                        passwordSecond = command.password,
                        passwordSecondError = null,
                        submissionError = null
                    )
                }
            }

            RegistrationUiCommand.Submit -> {
                submit()
            }
        }
    }

    private fun submit() {
        val current = _uiState.value
        val email = current.email.trim()
        val emailError = when {
            email.isEmpty() -> RegistrationEmailError.REQUIRED
            !Patterns.EMAIL_ADDRESS.matcher(email)
                .matches() -> RegistrationEmailError.INVALID_FORMAT

            else -> null
        }
        val passwordFirstError = when {
            current.passwordFirst.isEmpty() -> RegistrationPasswordError.REQUIRED
            current.passwordFirst.codePointCount(
                0,
                current.passwordFirst.length
            ) < MIN_PASSWORD_LENGTH ->
                RegistrationPasswordError.TOO_SHORT

            else -> null
        }
        val passwordSecondError = when {
            current.passwordSecond.isEmpty() -> RegistrationPasswordError.REQUIRED
            current.passwordSecond != current.passwordFirst -> RegistrationPasswordError.MISMATCH
            else -> null
        }
        val canSubmit =
            emailError == null && passwordFirstError == null && passwordSecondError == null
        _uiState.update {
            it.copy(
                emailError = emailError,
                passwordFirstError = passwordFirstError,
                passwordSecondError = passwordSecondError,
                isSubmitting = canSubmit,
                submissionError = null,
            )
        }
        if (!canSubmit) return

        viewModelScope.launch {
            when (val result = startRegistrationUseCase(email, current.passwordFirst)) {
                is StartRegistrationResult.Success -> {
                    _attempt.value = result.attempt
                    _uiState.value = RegistrationUiState(email = email)
                    effectChannel.send(RegistrationUiEffect.CodeSent)
                }

                is Error -> _uiState.update { state ->
                    when (result) {
                        Error.EmailExists -> state.copy(emailError = RegistrationEmailError.EMPLOYED)
                        Error.InvalidEmail -> state.copy(emailError = RegistrationEmailError.INVALID_FORMAT)
                        Error.InvalidPassword -> state.copy(passwordFirstError = RegistrationPasswordError.TOO_SHORT)
                        else -> state.copy(submissionError = result)
                    }.copy(isSubmitting = false)
                }
            }
        }
    }
}

const val MIN_PASSWORD_LENGTH = 8

enum class RegistrationUiEffect {
    CodeSent,
}

sealed interface RegistrationUiCommand {
    data class InputEmail(val email: String) : RegistrationUiCommand
    data class InputFirstPassword(val password: String) : RegistrationUiCommand
    data class InputSecondPassword(val password: String) : RegistrationUiCommand
    data object Submit : RegistrationUiCommand
}

data class RegistrationUiState(
    val email: String = "",
    val passwordFirst: String = "",
    val passwordSecond: String = "",
    val emailError: RegistrationEmailError? = null,
    val passwordFirstError: RegistrationPasswordError? = null,
    val passwordSecondError: RegistrationPasswordError? = null,
    val isSubmitting: Boolean = false,
    val submissionError: Error? = null,
)

enum class RegistrationEmailError {
    REQUIRED,
    INVALID_FORMAT,
    EMPLOYED
}

enum class RegistrationPasswordError {
    REQUIRED,
    TOO_SHORT,
    MISMATCH,
}
