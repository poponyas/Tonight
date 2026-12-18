package com.example.tonight.feature.profile.presentation.edit_profile

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.domain.model.isProfileNameTooLong
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.DeleteAvatarUseCase
import com.example.tonight.feature.profile.domain.usecase.GetProfileUseCase
import com.example.tonight.feature.profile.domain.usecase.UpdateProfileUseCase
import com.example.tonight.feature.profile.domain.usecase.UploadAvatarUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val updateProfileUseCase: UpdateProfileUseCase,
    private val uploadAvatarUseCase: UploadAvatarUseCase,
    private val deleteAvatarUseCase: DeleteAvatarUseCase,
    private val getProfileUseCase: GetProfileUseCase,
) : ViewModel() {
    private val args = savedStateHandle.toRoute<EditProfileRoute>()
    private var uploadedPhotoUri: Uri? = null
    private val _uiState = MutableStateFlow(
        EditProfileUiState(
            name = args.name,
            city = City(id = args.cityId, name = args.cityName, regionName = args.regionName),
            bio = args.bio,
        ),
    )
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    fun canSave(state: EditProfileUiState): Boolean = state.isSaveEnabled && (hasUnsavedChanges(state) || state.avatarNeedsRefresh)

    fun hasUnsavedChanges(state: EditProfileUiState): Boolean =
        (state.name.trim() != (state.persistedProfile?.displayName ?: args.name) ||
            state.city.id != (state.persistedProfile?.city?.id ?: args.cityId) ||
            state.bio.takeIf { it.isNotBlank() } !=
                (if (state.persistedProfile == null) args.bio.ifBlank { null } else state.persistedProfile.bio) ||
            (state.selectedPhotoUri != null && state.selectedPhotoUri != uploadedPhotoUri) || state.removeAvatarOnSave)

    fun processCommand(command: EditProfileCommand) {
        if (_uiState.value.isSaving || _uiState.value.savedProfile != null) return

        when (command) {
            is EditProfileCommand.SelectPhoto -> {
                uploadedPhotoUri = null
                _uiState.update {
                    it.copy(
                        selectedPhotoUri = command.uri,
                        removeAvatarOnSave = false,
                        avatarError = null,
                        avatarDeleteError = null,
                    )
                }
            }
            is EditProfileCommand.InputBio -> {
                _uiState.update { it.copy(bio = command.bio, saveError = null) }
            }
            is EditProfileCommand.InputName -> {
                _uiState.update { it.copy(name = command.name, saveError = null) }
            }
            EditProfileCommand.ToggleAvatarRemoval -> {
                _uiState.update {
                    it.copy(
                        selectedPhotoUri = null,
                        removeAvatarOnSave = !it.removeAvatarOnSave,
                        avatarError = null,
                        avatarDeleteError = null,
                    )
                }
            }
            is EditProfileCommand.Save -> saveProfile(command.currentProfile)
            is EditProfileCommand.UpdateCity -> {
                _uiState.update { it.copy(city = command.city, saveError = null) }
            }
        }
    }

    private fun saveProfile(currentProfile: Profile?) {
        val draft = _uiState.value
        if (!canSave(draft)) return

        _uiState.value = draft.copy(
            isSaving = true,
            saveError = null,
            avatarError = null,
            avatarDeleteError = null,
            avatarRefreshFailed = false,
        )
        viewModelScope.launch {
            val photoUri = draft.selectedPhotoUri
            val persisted = draft.persistedProfile
            val bio = draft.bio.takeIf { it.isNotBlank() }
            val baselineBio = if (persisted == null) args.bio.ifBlank { null } else persisted.bio
            val detailsChanged = draft.name.trim() != (persisted?.displayName ?: args.name) ||
                draft.city.id != (persisted?.city?.id ?: args.cityId) ||
                bio != baselineBio

            val avatarChanged = photoUri != null || draft.avatarNeedsRefresh || draft.removeAvatarOnSave

            // The profile fields and avatar are committed by separate API calls.
            if (detailsChanged) {
                val result = updateProfileUseCase(
                    displayName = draft.name.trim().takeIf { it != (persisted?.displayName ?: args.name) },
                    cityId = draft.city.id.takeIf { it != (persisted?.city?.id ?: args.cityId) },
                    bio = bio,
                    bioChanged = bio != baselineBio,
                )
                when (result) {
                    is ProfileResult.Error -> {
                        _uiState.update { it.copy(isSaving = false, saveError = result) }
                        return@launch
                    }
                    is ProfileResult.Success -> {
                        val profile = result.data
                        if (!avatarChanged) {
                            _uiState.update { it.copy(isSaving = false, savedProfile = profile) }
                            return@launch
                        }
                        _uiState.update {
                            it.copy(
                                name = profile.displayName,
                                city = profile.city,
                                bio = profile.bio.orEmpty(),
                                persistedProfile = profile,
                            )
                        }
                    }
                }
            }

            if (draft.removeAvatarOnSave) {
                val profile = _uiState.value.persistedProfile ?: currentProfile
                if (profile == null) {
                    _uiState.update {
                        it.copy(isSaving = false, avatarDeleteError = ProfileResult.Error.InvalidResponse)
                    }
                    return@launch
                }

                val removal = deleteAvatarUseCase()
                _uiState.update {
                    if (removal !is ProfileResult.Error) {
                        it.copy(
                            isSaving = false,
                            removeAvatarOnSave = false,
                            savedProfile = profile.copy(avatarUrl = null),
                            avatarNeedsRefresh = false,
                        )
                    } else {
                        it.copy(isSaving = false, avatarDeleteError = removal)
                    }
                }
                return@launch
            }

            if (photoUri != null && photoUri != uploadedPhotoUri) {
                when (val result = uploadAvatarUseCase(photoUri.toString())) {
                    is ProfileResult.Error -> {
                        _uiState.update { it.copy(isSaving = false, avatarError = result) }
                        return@launch
                    }
                    is ProfileResult.Success -> {
                        uploadedPhotoUri = photoUri
                        _uiState.update { it.copy(avatarNeedsRefresh = true) }
                    }
                }
            }

            when (val result = getProfileUseCase()) {
                is ProfileResult.Success -> _uiState.update {
                    it.copy(isSaving = false, savedProfile = result.data, avatarNeedsRefresh = false)
                }
                is ProfileResult.Error -> _uiState.update {
                    it.copy(isSaving = false, saveError = result, avatarRefreshFailed = true)
                }
            }
        }
    }
}

sealed interface EditProfileCommand {
    data class InputName(val name: String) : EditProfileCommand
    data class InputBio(val bio: String) : EditProfileCommand
    data class UpdateCity(val city: City) : EditProfileCommand
    data class SelectPhoto(val uri: Uri) : EditProfileCommand
    data object ToggleAvatarRemoval : EditProfileCommand
    data class Save(val currentProfile: Profile?) : EditProfileCommand
}

data class EditProfileUiState(
    val name: String,
    val city: City,
    val bio: String,
    val selectedPhotoUri: Uri? = null,
    val isSaving: Boolean = false,
    val saveError: ProfileResult.Error? = null,
    val savedProfile: Profile? = null,
    val persistedProfile: Profile? = null,
    val avatarError: ProfileResult.Error? = null,
    val removeAvatarOnSave: Boolean = false,
    val avatarDeleteError: ProfileResult.Error? = null,
    val avatarNeedsRefresh: Boolean = false,
    val avatarRefreshFailed: Boolean = false,
) {
    val isSaveEnabled: Boolean
        get() = name.isNotBlank() && !name.isProfileNameTooLong() && !isSaving && savedProfile == null
}
