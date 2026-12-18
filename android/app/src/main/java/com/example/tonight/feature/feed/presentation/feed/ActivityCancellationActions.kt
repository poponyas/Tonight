package com.example.tonight.feature.feed.presentation.feed

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.ui.components.ConfirmationDialog
import com.example.tonight.ui.theme.ScreenBackground

@Composable
fun ActivityOrganizerMenu(enabled: Boolean, onCancelActivity: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, enabled = enabled) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.activity_organizer_menu))
        }
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }, containerColor = ScreenBackground) {
            DropdownMenuItem(
                text = {
                    Text(stringResource(R.string.activity_cancel), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                },
                onClick = {
                    expanded = false
                    onCancelActivity()
                },
            )
        }
    }
}

@Composable
fun ActivityCancellationDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmationDialog(
        title = stringResource(R.string.activity_cancel_title, title),
        message = stringResource(R.string.activity_cancel_message),
        confirmText = stringResource(R.string.activity_cancel),
        dismissText = stringResource(R.string.activity_cancel_keep),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}

@StringRes
fun activityCancellationErrorMessage(error: ActivityResult.Error): Int = when (error) {
    ActivityResult.Error.ActivityStarted -> R.string.activity_cancel_started
    ActivityResult.Error.ActivityForbidden -> R.string.activity_cancel_forbidden
    ActivityResult.Error.Unauthorized -> R.string.activity_cancel_unauthorized
    ActivityResult.Error.NotFound -> R.string.activity_details_not_found
    else -> R.string.activity_cancel_error
}
