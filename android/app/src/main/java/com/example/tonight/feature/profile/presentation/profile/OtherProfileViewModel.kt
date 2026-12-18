package com.example.tonight.feature.profile.presentation.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.GetOtherProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed interface OtherProfileState {
    data object Loading : OtherProfileState
    data object Error : OtherProfileState
    data object NotFound : OtherProfileState
    data class Content(val profile: Profile) : OtherProfileState
}

@HiltViewModel
class OtherProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getProfile: GetOtherProfileUseCase,
) : ViewModel() {
    private val userId = runCatching { UUID.fromString(savedStateHandle.get<String>("userId")) }.getOrNull()
    private val _state = MutableStateFlow<OtherProfileState>(OtherProfileState.Loading)
    val state = _state.asStateFlow()

    init { load() }

    fun processCommand(command: OtherProfileCommand) {
        when (command) {
            OtherProfileCommand.Load -> load()
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.value = OtherProfileState.Loading
            val id = userId
            _state.value = if (id == null) OtherProfileState.NotFound else when (val result = getProfile(id)) {
                is ProfileResult.Success -> OtherProfileState.Content(result.data)
                ProfileResult.Error.NotFound -> OtherProfileState.NotFound
                is ProfileResult.Error -> OtherProfileState.Error
            }
        }
    }
}

sealed interface OtherProfileCommand {
    data object Load : OtherProfileCommand
}
