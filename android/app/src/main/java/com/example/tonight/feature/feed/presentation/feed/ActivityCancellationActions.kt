package com.example.tonight.feature.feed.presentation.feed

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.tonight.R
import com.example.tonight.ui.theme.ScreenBackground
import com.example.tonight.feature.feed.domain.result.ActivityResult

@Composable
internal fun ActivityOrganizerMenu(enabled: Boolean, onCancelActivity: () -> Unit) {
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
internal fun ActivityCancellationDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.activity_cancel_title, title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(stringResource(R.string.activity_cancel_message))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                    Text(stringResource(R.string.activity_cancel_keep), style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(),
                ) {
                    Text(stringResource(R.string.activity_cancel), style = MaterialTheme.typography.labelLarge)
                }
                }
            }
        }
    }
}

@StringRes
internal fun activityCancellationErrorMessage(error: ActivityResult.Error): Int = when (error) {
    ActivityResult.Error.ActivityStarted -> R.string.activity_cancel_started
    ActivityResult.Error.ActivityForbidden -> R.string.activity_cancel_forbidden
    ActivityResult.Error.Unauthorized -> R.string.activity_cancel_unauthorized
    ActivityResult.Error.NotFound -> R.string.activity_details_not_found
    else -> R.string.activity_cancel_error
}
