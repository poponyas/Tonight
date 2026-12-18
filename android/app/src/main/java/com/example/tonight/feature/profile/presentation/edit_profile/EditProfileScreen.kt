package com.example.tonight.feature.profile.presentation.edit_profile

import android.net.Uri
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.profile.domain.model.MAX_PROFILE_NAME_LENGTH
import com.example.tonight.feature.profile.domain.model.isProfileNameTooLong
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.ui.components.BackButtonRow
import com.example.tonight.ui.components.CitySelectionRow
import com.example.tonight.ui.components.ConfirmationDialog
import com.example.tonight.ui.components.PrimaryButton
import com.example.tonight.ui.theme.TonightTheme

@Composable
fun EditProfileScreen(
    name: String,
    cityName: String?,
    bio: String,
    onNameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onEditAvatar: () -> Unit,
    onSelectCity: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onLogout: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    isAccountActionWorking: Boolean = false,
    accountError: String? = null,
    isSaveEnabled: Boolean = true,
    isSaving: Boolean = false,
    saveError: ProfileResult.Error? = null,
    photoUri: Uri? = null,
    avatarUrl: String? = null,
    avatarError: ProfileResult.Error? = null,
    avatarRefreshFailed: Boolean = false,
    onToggleAvatarRemoval: (() -> Unit)? = null,
    removeAvatarOnSave: Boolean = false,
    avatarDeleteError: ProfileResult.Error? = null,
) {
    val focusManager = LocalFocusManager.current
    val locked = isSaving || isAccountActionWorking
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete && !locked) {
        ConfirmationDialog(
            title = stringResource(R.string.profile_delete_title),
            destructive = true,
            message = stringResource(R.string.profile_delete_confirmation),
            confirmText = stringResource(R.string.profile_delete_action),
            dismissText = stringResource(R.string.profile_delete_cancel),
            onConfirm = {
                confirmDelete = false
                onDeleteAccount()
            },
            onDismiss = { confirmDelete = false },
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(focusManager) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
            .safeDrawingPadding()
            .imePadding(),
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButtonRow(
                    enabled = !locked,                    onBack = {
                        focusManager.clearFocus()
                        onBackClick()
                    },
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }, enabled = !locked) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.profile_account_menu))
                    }
                    DropdownMenu(expanded = menuExpanded && !locked, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.auth_logout_action)) },
                            onClick = {
                                menuExpanded = false
                                onLogout()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.profile_delete_action)) },
                            onClick = {
                                menuExpanded = false
                                confirmDelete = true
                            },
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (accountError != null) {
                    Text(
                        text = accountError,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                val message = when {
                    avatarError != null -> when (avatarError) {
                        ProfileResult.Error.TooLarge -> R.string.edit_profile_avatar_too_large
                        ProfileResult.Error.UnsupportedFormat -> null
                        ProfileResult.Error.InvalidFile, ProfileResult.Error.UnreadableFile ->
                            R.string.edit_profile_avatar_unreadable
                        ProfileResult.Error.Connection -> R.string.edit_profile_save_connection
                        else -> R.string.edit_profile_avatar_upload_error
                    }
                    avatarRefreshFailed -> R.string.edit_profile_avatar_refresh_error
                    saveError == ProfileResult.Error.InvalidInput -> R.string.edit_profile_invalid_input
                    saveError == ProfileResult.Error.Connection -> R.string.edit_profile_save_connection
                    saveError != null -> R.string.edit_profile_save_error
                    else -> null
                }
                if (message != null) {
                    Text(
                        text = stringResource(message),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                PrimaryButton(
                    text = stringResource(
                        if (isSaving) R.string.edit_profile_saving else R.string.edit_profile_save,
                    ),
                    enabled = !locked && isSaveEnabled,
                    onClick = {
                        focusManager.clearFocus()
                        onSave()
                    },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AvatarEdit(
                    displayName = name,
                    onEditClick = {
                        focusManager.clearFocus()
                        onEditAvatar()
                    },
                    imageSource = photoUri?.toString() ?: avatarUrl,
                    enabled = !locked,
                )
                if (onToggleAvatarRemoval != null) {
                    TextButton(onClick = onToggleAvatarRemoval, enabled = !locked) {
                        Text(
                            text = stringResource(
                                if (removeAvatarOnSave) R.string.edit_profile_avatar_undo_removal
                                else R.string.edit_profile_avatar_remove,
                            ),
                        )
                    }
                }
                val avatarMessage = when {
                    avatarDeleteError == ProfileResult.Error.Connection -> R.string.edit_profile_save_connection
                    avatarDeleteError != null -> R.string.edit_profile_avatar_delete_error
                    avatarError == ProfileResult.Error.UnsupportedFormat -> R.string.edit_profile_avatar_format
                    else -> null
                }
                if (avatarMessage != null) {
                    Text(
                        text = stringResource(avatarMessage),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            EditProfileField(
                label = stringResource(R.string.auth_registration_profile_name_label),
                placeholder = stringResource(R.string.auth_registration_profile_name_placeholder),
                error = when {
                    name.isBlank() -> stringResource(R.string.edit_profile_name_required)
                    name.isProfileNameTooLong() -> stringResource(R.string.auth_registration_profile_name_too_long, MAX_PROFILE_NAME_LENGTH)
                    else -> null
                },
                value = name,
                onValueChange = onNameChange,
                enabled = !locked,
                singleLine = true,
            )

            CitySelectionRow(
                enabled = !locked,                cityName = cityName,
                onClick = {
                    focusManager.clearFocus()
                    onSelectCity()
                },
            )

            EditProfileField(
                label = stringResource(R.string.edit_profile_bio_label),
                placeholder = stringResource(R.string.profile_about_empty),
                value = bio,
                onValueChange = onBioChange,
                enabled = !locked,
                minLines = 3,
            )
        }
    }
}

@Preview(showSystemUi = true, showBackground = true)
@Composable
private fun EditProfilePreview() {
    var name by rememberSaveable { mutableStateOf("Тарас") }
    var bio by rememberSaveable { mutableStateOf("Люблю прогулки и настольные игры.") }

    TonightTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            EditProfileScreen(
                name = name,
                cityName = "Казань",
                bio = bio,
                onNameChange = { name = it },
                onBioChange = { bio = it },
                onBackClick = {},
                onEditAvatar = {},
                onSelectCity = {},
                onSave = {},
            )
        }
    }
}
