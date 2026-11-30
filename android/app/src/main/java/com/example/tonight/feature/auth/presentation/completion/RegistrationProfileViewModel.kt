package com.example.tonight.feature.auth.presentation.completion

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class RegistrationProfileViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(RegistrationProfileUiState())
    val uiState: StateFlow<RegistrationProfileUiState> = _uiState.asStateFlow()

    fun processCommand(command: RegistrationProfileCommand) {
        when (command) {
            is RegistrationProfileCommand.InputName -> {
                _uiState.update {
                    it.copy(name = command.name)
                }
            }
            is RegistrationProfileCommand.SelectCity -> {
                _uiState.update {
                    it.copy(selectedCity = command.city)
                }
            }
        }
    }
}

data class RegistrationProfileUiState(
    val name: String = "",
    val selectedCity: RegistrationCity? = null
) {
    val canContinue: Boolean
        get() = name.isNotBlank() && selectedCity != null
}

data class RegistrationCity(val id: Long, val name: String)

sealed interface RegistrationProfileCommand {
    data class InputName(val name: String) : RegistrationProfileCommand
    data class SelectCity(val city: RegistrationCity) : RegistrationProfileCommand
}
