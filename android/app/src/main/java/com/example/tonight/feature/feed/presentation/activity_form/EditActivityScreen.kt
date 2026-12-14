package com.example.tonight.feature.feed.presentation.activity_form

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.result.ActivityResult

@Composable
internal fun EditActivityScreen(
    state: EditActivityUiState,
    onDraftChange: ((ActivityFormDraft) -> ActivityFormDraft) -> Unit,
    onSelectCity: () -> Unit,
    onRetryActivity: () -> Unit,
    onRetryInterests: () -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    if (state !is EditActivityUiState.Content) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            ActivityFormHeader(R.string.activity_edit_title, onBack)
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (state) {
                    EditActivityUiState.Loading -> CircularProgressIndicator()
                    is EditActivityUiState.LoadError -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val notFound = state.error == ActivityResult.Error.NotFound
                        Text(stringResource(
                            if (notFound) R.string.activity_details_not_found
                            else R.string.activity_details_load_error,
                        ))
                        if (!notFound) {
                            TextButton(onClick = onRetryActivity) { Text(stringResource(R.string.feed_retry)) }
                        }
                    }
                    is EditActivityUiState.Content -> Unit
                }
            }
        }
        return
    }

    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val requestBack = {
        if (!state.form.isLocked) {
            if (state.hasUnsavedChanges) showDiscardDialog = true else onBack()
        }
    }
    BackHandler(enabled = state.form.isLocked || state.hasUnsavedChanges, onBack = requestBack)

    ActivityFormScreen(
        title = R.string.activity_edit_title,
        submitLabel = R.string.activity_edit_save,
        state = state.form,
        onDraftChange = onDraftChange,
        onSelectCity = onSelectCity,
        onRetryInterests = onRetryInterests,
        onSubmit = onSubmit,
        onBack = requestBack,
        canSubmit = state.hasUnsavedChanges,
    )

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.activity_edit_discard_title)) },
            text = { Text(stringResource(R.string.activity_edit_discard_message)) },
            confirmButton = {
                TextButton(onClick = onBack) { Text(stringResource(R.string.activity_edit_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.activity_edit_continue))
                }
            },
        )
    }
}
