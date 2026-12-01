package com.example.tonight.feature.auth.presentation.registration

import android.util.Patterns
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class RegistrationViewModel @Inject constructor(

): ViewModel() {

    private val _uiState = MutableStateFlow(RegistrationUiState())
    val uiState: StateFlow<RegistrationUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<RegistrationUiEffect>(Channel.CONFLATED)
    val effects = effectChannel.receiveAsFlow()

    fun processCommand(command: RegistrationUiCommand) {
        when (command) {
            is RegistrationUiCommand.InputEmail -> {
                _uiState.update {
                    it.copy(email = command.email, emailError = null)
                }
            }
            is RegistrationUiCommand.InputFirstPassword -> {
                _uiState.update {
                    it.copy(passwordFirst = command.password, passwordFirstError = false)
                }
            }
            is RegistrationUiCommand.InputSecondPassword -> {
                _uiState.update {
                    it.copy(passwordSecond = command.password, passwordSecondError = false)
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
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> RegistrationEmailError.INVALID_FORMAT
            else -> null
        }
        val passwordFirstError = current.passwordFirst.isEmpty()
        val passwordSecondError = current.passwordSecond.isEmpty()
        _uiState.update { it.copy(emailError = emailError, passwordFirstError = passwordFirstError, passwordSecondError = passwordSecondError) }
        if (emailError != null ||  passwordFirstError || passwordSecondError) return

        effectChannel.trySend(RegistrationUiEffect.RegistrationUnavailable(email))
    }
}

sealed interface RegistrationUiEffect {
    data class RegistrationUnavailable(val email: String) : RegistrationUiEffect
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
    val passwordFirstError: Boolean = false,
    val passwordSecondError: Boolean = false
)

enum class RegistrationEmailError {
    REQUIRED,
    INVALID_FORMAT,
    EMPLOYED
}
