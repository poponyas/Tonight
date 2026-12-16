package com.example.tonight.feature.profile.presentation.edit_profile

import android.net.Uri
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.sp
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthBackButton
import com.example.tonight.feature.auth.presentation.components.AuthPrimaryButton
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.ui.components.ConfirmationDialog
import com.example.tonight.feature.profile.domain.result.UploadAvatarResult
import com.example.tonight.feature.profile.presentation.components.ProfileAvatar
import com.example.tonight.ui.components.CitySelectionRow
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
    avatarError: UploadAvatarResult.Error? = null,
    avatarRefreshFailed: Boolean = false,
    onToggleAvatarRemoval: (() -> Unit)? = null,
    removeAvatarOnSave: Boolean = false,
    avatarDeleteError: ProfileResult.Error? = null,
) {
    val focusManager = LocalFocusManager.current
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.profile_delete_title),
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
                AuthBackButton(
                    onBack = {
                        focusManager.clearFocus()
                        onBackClick()
                    },
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }, enabled = !isSaving && !isAccountActionWorking) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.profile_account_menu))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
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
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                val message = when {
                    avatarError != null -> when (avatarError) {
                        UploadAvatarResult.Error.TooLarge -> R.string.edit_profile_avatar_too_large
                        UploadAvatarResult.Error.UnsupportedFormat -> null
                        UploadAvatarResult.Error.InvalidFile, UploadAvatarResult.Error.UnreadableFile ->
                            R.string.edit_profile_avatar_unreadable
                        UploadAvatarResult.Error.Connection -> R.string.edit_profile_save_connection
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
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                AuthPrimaryButton(
                    text = stringResource(
                        if (isSaving) R.string.edit_profile_saving else R.string.edit_profile_save,
                    ),
                    enabled = isSaveEnabled,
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
                    enabled = !isSaving,
                )
                if (onToggleAvatarRemoval != null) {
                    TextButton(onClick = onToggleAvatarRemoval, enabled = !isSaving) {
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
                    avatarError == UploadAvatarResult.Error.UnsupportedFormat -> R.string.edit_profile_avatar_format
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
                value = name,
                onValueChange = onNameChange,
                enabled = !isSaving,
                singleLine = true,
            )

            CitySelectionRow(
                cityName = cityName,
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
                enabled = !isSaving,
                minLines = 3,
            )
        }
    }
}

@Composable
private fun EditProfileField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    singleLine: Boolean = false,
    minLines: Int = 1,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = typography.labelMedium)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(text = placeholder, style = typography.bodyMedium) },
            textStyle = typography.bodyMedium,
            singleLine = singleLine,
            minLines = minLines,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceVariant,
                unfocusedContainerColor = colors.surfaceVariant,
                focusedBorderColor = colors.secondary,
                unfocusedBorderColor = colors.outline,
                cursorColor = colors.secondary,
            ),
        )
    }
}


@Composable
private fun AvatarEdit(
    displayName: String,
    onEditClick: () -> Unit,
    imageSource: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Box(modifier = modifier.size(160.dp)) {
        ProfileAvatar(
            displayName = displayName,
            imageSource = imageSource,
            initialStyle = MaterialTheme.typography.headlineSmall.copy(fontSize = 50.sp, lineHeight = 50.sp),
            modifier = Modifier.fillMaxSize(),
        )

        FilledIconButton(
            onClick = onEditClick,
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.edit_profile_avatar),
                modifier = Modifier.size(20.dp),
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
