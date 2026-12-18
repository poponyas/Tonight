package com.example.tonight.navigation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.session.ActiveAccount
import com.example.tonight.feature.auth.presentation.session.AuthSessionCommand
import com.example.tonight.feature.auth.presentation.session.AuthSessionUiState
import com.example.tonight.feature.auth.presentation.session.AuthSessionViewModel
import com.example.tonight.feature.auth.presentation.session.messageRes
import com.example.tonight.feature.catalog.presentation.city.CitySelectionScreen
import com.example.tonight.feature.feed.presentation.feed.FeedCommand
import com.example.tonight.feature.feed.presentation.feed.FeedViewModel
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.presentation.edit_interests.EditProfileInterestsCommand
import com.example.tonight.feature.profile.presentation.edit_interests.EditProfileInterestsScreen
import com.example.tonight.feature.profile.presentation.edit_interests.EditProfileInterestsViewModel
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileCommand
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileRoute
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileScreen
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileViewModel
import com.example.tonight.feature.profile.presentation.profile.OtherProfileScreen
import com.example.tonight.feature.profile.presentation.profile.ProfileCommand
import com.example.tonight.feature.profile.presentation.profile.ProfileScreen
import com.example.tonight.feature.profile.presentation.profile.ProfileUiState
import com.example.tonight.feature.profile.presentation.profile.ProfileViewModel
import com.example.tonight.ui.components.DiscardChangesDialog

fun NavGraphBuilder.profileGraph(
    navController: NavHostController,
    accountState: State<ActiveAccount?>,
    sessionState: State<AuthSessionUiState>,
    authSessionViewModel: AuthSessionViewModel,
) {
    composable<ProfileRoute> {
        if (accountState.value?.onboardingComplete == true) {
            ProfileScreen(
                onEditProfile = { profile ->
                    navController.navigate(
                        EditProfileRoute(
                            name = profile.displayName,
                            cityId = profile.city.id,
                            cityName = profile.city.name,
                            regionName = profile.city.regionName,
                            bio = profile.bio.orEmpty(),
                        ),
                    ) {
                        launchSingleTop = true
                    }
                },
                onEditInterests = {
                    navController.navigate(EditProfileInterestsRoute) { launchSingleTop = true }
                },
                modifier = Modifier.safeDrawingPadding(),
            )
        }
    }

    composable<OtherProfileRoute> {
        OtherProfileScreen(onBack = { navController.popBackStack() })
    }

    composable<EditProfileRoute> { entry ->
        if (accountState.value?.onboardingComplete == true) {
            val viewModel: EditProfileViewModel = hiltViewModel(entry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            val profileEntry = remember(entry) {
                navController.getBackStackEntry<ProfileRoute>()
            }
            val profileViewModel: ProfileViewModel = hiltViewModel(profileEntry)

            fun isLocked() = viewModel.uiState.value.isSaving ||
                profileViewModel.deleting.value || authSessionViewModel.uiState.value.isWorking

            val feedEntry = remember(entry) { navController.getBackStackEntry<Feed>() }
            val feedViewModel = hiltViewModel<FeedViewModel>(feedEntry)

            val onBack: () -> Unit = {
                if (navController.currentBackStackEntry == entry && !isLocked()) {
                    if (viewModel.uiState.value.avatarNeedsRefresh) profileViewModel.processCommand(ProfileCommand.LoadProfile)
                    navController.popBackStack()
                }
            }
            val discard = rememberSaveable { mutableStateOf(false) }
            val requestBack: () -> Unit = {
                if (!isLocked()) {
                    if (viewModel.hasUnsavedChanges(viewModel.uiState.value)) discard.value = true else onBack()
                }
            }
            BackHandler(onBack = requestBack)
            if (discard.value) {
                DiscardChangesDialog(onConfirm = onBack, onDismiss = { discard.value = false })
            }
            LaunchedEffect(state.persistedProfile, state.savedProfile) {
                val savedProfile = state.savedProfile
                val updatedProfile = savedProfile ?: state.persistedProfile
                if (updatedProfile != null && navController.currentBackStackEntry == entry) {
                    profileViewModel.processCommand(ProfileCommand.ApplySavedProfile(updatedProfile))
                    feedViewModel.processCommand(FeedCommand.OnProfileCityChanged(updatedProfile.city))
                    if (savedProfile != null) navController.popBackStack()
                }
            }
            val photoPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.PickVisualMedia(),
            ) { uri ->
                if (uri != null && !isLocked()) {
                    viewModel.processCommand(EditProfileCommand.SelectPhoto(uri))
                }
            }
            val profileState = profileViewModel.uiState.collectAsStateWithLifecycle().value
            val currentProfile = (profileState as? ProfileUiState.Success)?.profile
            val deleting = profileViewModel.deleting.collectAsStateWithLifecycle().value
            val deleteError = profileViewModel.deleteError.collectAsStateWithLifecycle().value
            EditProfileScreen(
                onLogout = { if (!isLocked()) authSessionViewModel.processCommand(AuthSessionCommand.Logout) },
                onDeleteAccount = { if (!isLocked()) profileViewModel.processCommand(ProfileCommand.DeleteAccount) },
                isAccountActionWorking = deleting || sessionState.value.isWorking,
                accountError = when (deleteError) {
                    ProfileResult.Error.ActiveOrganizedActivity -> stringResource(R.string.profile_delete_active_activity)
                    ProfileResult.Error.Connection -> stringResource(R.string.profile_delete_connection)
                    ProfileResult.Error.Server -> stringResource(R.string.profile_delete_server)
                    ProfileResult.Error.Unauthorized -> stringResource(R.string.profile_delete_session)
                    ProfileResult.Error.Storage -> stringResource(R.string.profile_delete_storage)
                    null -> sessionState.value.actionError?.let { stringResource(it.messageRes()) }
                    else -> stringResource(R.string.profile_delete_error)
                },
                name = state.name,
                cityName = state.city.name,
                bio = state.bio,
                onNameChange = { if (!isLocked()) viewModel.processCommand(EditProfileCommand.InputName(it)) },
                onBioChange = { if (!isLocked()) viewModel.processCommand(EditProfileCommand.InputBio(it)) },
                onBackClick = requestBack,
                onEditAvatar = {
                    if (!isLocked()) {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }
                },
                onSelectCity = {
                    if (!isLocked()) {
                        navController.navigate(EditProfileCityRoute) { launchSingleTop = true }
                    }
                },
                onSave = { if (!isLocked()) viewModel.processCommand(EditProfileCommand.Save(currentProfile)) },
                isSaveEnabled = viewModel.canSave(state),
                isSaving = state.isSaving,
                saveError = state.saveError,
                photoUri = state.selectedPhotoUri,
                avatarUrl = currentProfile?.avatarUrl,
                onToggleAvatarRemoval = if (currentProfile?.avatarUrl != null || state.avatarNeedsRefresh) {
                    { if (!isLocked()) viewModel.processCommand(EditProfileCommand.ToggleAvatarRemoval) }
                } else null,
                removeAvatarOnSave = state.removeAvatarOnSave,
                avatarDeleteError = state.avatarDeleteError,
                avatarError = state.avatarError,
                avatarRefreshFailed = state.avatarRefreshFailed,
            )
        }
    }

    composable<EditProfileCityRoute> { entry ->
        if (accountState.value?.onboardingComplete == true) {
            val editEntry = remember(entry) {
                navController.getBackStackEntry<EditProfileRoute>()
            }
            val viewModel: EditProfileViewModel = hiltViewModel(editEntry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            CitySelectionScreen(
                selectedCityId = state.city.id,
                onBack = {
                    if (navController.currentBackStackEntry == entry) {
                        navController.popBackStack()
                    }
                },
                onCitySelected = { city ->
                    if (navController.currentBackStackEntry == entry) {
                        viewModel.processCommand(EditProfileCommand.UpdateCity(city))
                        navController.popBackStack()
                    }
                },
            )
        }
    }

    composable<EditProfileInterestsRoute> { entry ->
        if (accountState.value?.onboardingComplete == true) {
            val profileEntry = remember(entry) {
                navController.getBackStackEntry<ProfileRoute>()
            }
            val profileViewModel: ProfileViewModel = hiltViewModel(profileEntry)
            val profileState = profileViewModel.uiState.collectAsStateWithLifecycle().value
            val viewModel: EditProfileInterestsViewModel = hiltViewModel(entry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value

            LaunchedEffect(profileState) {
                when (profileState) {
                    is ProfileUiState.Success -> viewModel.initialize(profileState.profile.interests)
                    ProfileUiState.Error -> if (navController.currentBackStackEntry == entry) {
                        navController.popBackStack()
                    }
                    ProfileUiState.Loading -> Unit
                }
            }
            LaunchedEffect(state?.savedInterests) {
                val interests = state?.savedInterests ?: return@LaunchedEffect
                if (navController.currentBackStackEntry == entry) {
                    profileViewModel.processCommand(ProfileCommand.ApplySavedInterests(interests))
                    navController.popBackStack()
                }
            }

            if (state == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                EditProfileInterestsScreen(
                    state = state,
                    onToggle = { viewModel.processCommand(EditProfileInterestsCommand.Toggle(it)) },
                    onSave = { viewModel.processCommand(EditProfileInterestsCommand.Save) },
                    onBack = {
                        if (navController.currentBackStackEntry == entry &&
                            viewModel.uiState.value?.isSaving != true
                        ) {
                            navController.popBackStack()
                        }
                    },
                )
            }
        }
    }
}
