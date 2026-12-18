package com.example.tonight.feature.auth.presentation.registration.profile

import androidx.lifecycle.ViewModel
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.profile.domain.model.isProfileNameTooLong
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class RegistrationProfileViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(RegistrationProfileUiState())
    val uiState: StateFlow<RegistrationProfileUiState> = _uiState.asStateFlow()

    fun processCommand(command: RegistrationProfileCommand) {
        when (command) {
            is RegistrationProfileCommand.InputName -> {
                _uiState.update { it.copy(name = command.name) }
            }

            is RegistrationProfileCommand.SelectCity -> {
                _uiState.update { it.copy(selectedCity = command.city) }
            }
        }
    }
}

data class RegistrationProfileUiState(
    val name: String = "",
    val selectedCity: City? = null,
) {
    val isNameTooLong: Boolean
        get() = name.isProfileNameTooLong()

    val canContinue: Boolean
        get() = name.isNotBlank() && !isNameTooLong && selectedCity != null
}

sealed interface RegistrationProfileCommand {
    data class InputName(val name: String) : RegistrationProfileCommand
    data class SelectCity(val city: City) : RegistrationProfileCommand
}
