package com.example.tonight.feature.auth.presentation.registration.interests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.result.CompleteRegistrationResult
import com.example.tonight.feature.auth.domain.result.CompleteRegistrationResult.Error
import com.example.tonight.feature.auth.domain.usecase.CompleteRegistrationUseCase
import com.example.tonight.feature.auth.presentation.registration.profile.RegistrationProfileUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegistrationCompletionViewModel @Inject constructor(
    private val completeRegistration: CompleteRegistrationUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegistrationCompletionUiState())
    val uiState = _uiState.asStateFlow()

    fun processCommand(command: RegistrationCompletionCommand) {
        when (command) {
            is RegistrationCompletionCommand.Submit -> submit(command.token, command.profile, command.interestIds)
        }
    }

    private fun submit(token: String, profile: RegistrationProfileUiState, interestIds: Set<Long>) {
        if (!_uiState.value.canSubmit || interestIds.isEmpty()) return
        val city = profile.selectedCity
        if (city == null || !profile.canContinue) {
            _uiState.value = RegistrationCompletionUiState(error = Error.InvalidRequest)
            return
        }

        _uiState.value = RegistrationCompletionUiState(isSubmitting = true)
        viewModelScope.launch {
            _uiState.value = when (val result =
                completeRegistration(token, profile.name, city.id, interestIds)) {
                is CompleteRegistrationResult.Success -> RegistrationCompletionUiState(isCompleted = true)
                is Error -> RegistrationCompletionUiState(error = result)
            }
        }
    }
}

data class RegistrationCompletionUiState(
    val isSubmitting: Boolean = false,
    val isCompleted: Boolean = false,
    val error: Error? = null,
) {
    val canSubmit: Boolean
        get() = !isSubmitting && !isCompleted && when (error) {
            Error.InvalidCity, Error.AttemptNotFound, Error.AttemptExpired,
            Error.AlreadyCompleted, Error.EmailExists, Error.Storage -> false

            else -> true
        }
}

sealed interface RegistrationCompletionCommand {
    data class Submit(val token: String, val profile: RegistrationProfileUiState, val interestIds: Set<Long>) : RegistrationCompletionCommand
}
