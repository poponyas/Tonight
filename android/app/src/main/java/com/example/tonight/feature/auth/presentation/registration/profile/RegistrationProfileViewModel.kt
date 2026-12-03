package com.example.tonight.feature.auth.presentation.registration.profile

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

internal const val MAX_REGISTRATION_NAME_LENGTH = 80

@HiltViewModel
class RegistrationProfileViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private companion object {
        const val NAME_KEY = "profileName"
        const val CITY_KEY = "profileCity"
        const val CITY_ID_KEY = "cityId"
        const val CITY_NAME_KEY = "cityName"
    }

    private val _uiState = MutableStateFlow(
        RegistrationProfileUiState(
            name = savedStateHandle.get<String>(NAME_KEY).orEmpty(),
            selectedCity = savedStateHandle.get<Bundle>(CITY_KEY)?.let { city ->
                city.getString(CITY_NAME_KEY)?.let { name ->
                    RegistrationCity(city.getLong(CITY_ID_KEY), name)
                }
            },
        ),
    )
    val uiState: StateFlow<RegistrationProfileUiState> = _uiState.asStateFlow()

    fun processCommand(command: RegistrationProfileCommand) {
        when (command) {
            is RegistrationProfileCommand.InputName -> {
                savedStateHandle[NAME_KEY] = command.name
                _uiState.update { it.copy(name = command.name) }
            }
            is RegistrationProfileCommand.SelectCity -> {
                savedStateHandle[CITY_KEY] = Bundle().apply {
                    putLong(CITY_ID_KEY, command.city.id)
                    putString(CITY_NAME_KEY, command.city.name)
                }
                _uiState.update { it.copy(selectedCity = command.city) }
            }
        }
    }
}

data class RegistrationProfileUiState(
    val name: String = "",
    val selectedCity: RegistrationCity? = null,
) {
    val isNameTooLong: Boolean
        get() = name.trim().let { it.codePointCount(0, it.length) > MAX_REGISTRATION_NAME_LENGTH }

    val canContinue: Boolean
        get() = name.isNotBlank() && !isNameTooLong && selectedCity != null
}

data class RegistrationCity(val id: Long, val name: String)

sealed interface RegistrationProfileCommand {
    data class InputName(val name: String) : RegistrationProfileCommand
    data class SelectCity(val city: RegistrationCity) : RegistrationProfileCommand
}
