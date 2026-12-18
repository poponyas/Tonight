package com.example.tonight.feature.profile.presentation.edit_interests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.UpdateProfileInterestsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EditProfileInterestsViewModel @Inject constructor(
    private val updateProfileInterests: UpdateProfileInterestsUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow<EditProfileInterestsUiState?>(null)
    val uiState = _uiState.asStateFlow()

    fun initialize(interests: List<Interest>) {
        if (_uiState.value != null) return

        _uiState.value = EditProfileInterestsUiState(
            originalInterests = interests,
            selectedIds = interests.map { it.id }.toSet(),
        )
    }

    fun processCommand(command: EditProfileInterestsCommand) {
        when (command) {
            is EditProfileInterestsCommand.Toggle -> toggle(command.interestId)
            EditProfileInterestsCommand.Save -> save()
        }
    }

    private fun toggle(interestId: Long) {
        val state = _uiState.value ?: return
        if (!state.canSave) return

        val selected = if (interestId in state.selectedIds) {
            state.selectedIds - interestId
        } else {
            state.selectedIds + interestId
        }
        _uiState.value = state.copy(selectedIds = selected, error = null)
    }

    private fun save() {
        val draft = _uiState.value ?: return
        if (!draft.canSave) return

        _uiState.value = draft.copy(isSaving = true, error = null)
        viewModelScope.launch {
            val result = updateProfileInterests(draft.selectedIds.toList())
            _uiState.update {
                when (result) {
                    is ProfileResult.Success -> draft.copy(savedInterests = result.data, error = null)
                    is ProfileResult.Error -> draft.copy(error = result)
                }
            }
        }
    }
}

data class EditProfileInterestsUiState(
    val originalInterests: List<Interest>,
    val selectedIds: Set<Long>,
    val isSaving: Boolean = false,
    val error: ProfileResult.Error? = null,
    val savedInterests: List<Interest>? = null,
) {
    val canSave: Boolean
        get() = !isSaving && savedInterests == null
}

sealed interface EditProfileInterestsCommand {
    data class Toggle(val interestId: Long) : EditProfileInterestsCommand
    data object Save : EditProfileInterestsCommand
}
