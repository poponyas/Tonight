package com.example.tonight.feature.profile.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.DeleteAccountUseCase
import com.example.tonight.feature.profile.domain.usecase.GetProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val getProfileUseCase: GetProfileUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _deleting = MutableStateFlow(false)
    val deleting = _deleting.asStateFlow()
    private val _deleteError = MutableStateFlow<ProfileResult.Error?>(null)
    val deleteError = _deleteError.asStateFlow()

    fun processCommand(command: ProfileCommand) {
        when (command) {
            ProfileCommand.DeleteAccount -> deleteAccount()
            is ProfileCommand.ApplySavedProfile -> applySavedProfile(command.profile)
            is ProfileCommand.ApplySavedInterests -> applySavedInterests(command.interests)
            is ProfileCommand.RefreshAvatarLink -> refreshAvatarLink(command.failedUrl)
            ProfileCommand.LoadProfile -> loadProfile()
        }
    }

    private fun deleteAccount() {
        if (_deleting.value) return
        _deleting.value = true
        _deleteError.value = null
        viewModelScope.launch {
            _deleteError.value = deleteAccountUseCase() as? ProfileResult.Error
            _deleting.value = false
        }
    }

    init {
        loadProfile()
    }

    private fun applySavedProfile(profile: Profile) {
        _uiState.value = ProfileUiState.Success(profile)
    }

    private fun applySavedInterests(interests: List<Interest>) {
        _uiState.update { state ->
            if (state is ProfileUiState.Success) {
                state.copy(profile = state.profile.copy(interests = interests))
            } else {
                state
            }
        }
    }

    private var refreshedAvatar: String? = null

    private fun refreshAvatarLink(failedUrl: String) {
        val current = _uiState.value as? ProfileUiState.Success ?: return
        val avatar = failedUrl.substringBefore('?')
        if (current.profile.avatarUrl != failedUrl || refreshedAvatar == avatar) return

        refreshedAvatar = avatar
        viewModelScope.launch {
            val result = getProfileUseCase()
            if (result is ProfileResult.Success) {
                _uiState.update { state ->
                    if (state is ProfileUiState.Success && state.profile.avatarUrl == failedUrl) {
                        state.copy(profile = state.profile.copy(avatarUrl = result.data.avatarUrl))
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun loadProfile() {
        refreshedAvatar = null
        viewModelScope.launch {
            _uiState.value = ProfileUiState.Loading

            _uiState.value = when (val result = getProfileUseCase()) {
                is ProfileResult.Success -> ProfileUiState.Success(result.data)
                is ProfileResult.Error -> ProfileUiState.Error
            }
        }
    }
}

sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data object Error : ProfileUiState
    data class Success(
        val profile: Profile
    ) : ProfileUiState
}

sealed interface ProfileCommand {
    data object DeleteAccount : ProfileCommand
    data class ApplySavedProfile(val profile: Profile) : ProfileCommand
    data class ApplySavedInterests(val interests: List<Interest>) : ProfileCommand
    data class RefreshAvatarLink(val failedUrl: String) : ProfileCommand
    data object LoadProfile : ProfileCommand
}
