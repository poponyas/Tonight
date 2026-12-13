package com.example.tonight.feature.feed.presentation.feed

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.result.ActivityResult

@Composable
internal fun ParticipationActions(
    state: ActivityDetailsUiState.Content,
    status: ActivityDetailsStatus,
    isSignedIn: Boolean,
    onParticipationClick: () -> Unit,
) {
    val label = when (status) {
        ActivityDetailsStatus.Cancelled -> R.string.activity_status_cancelled
        ActivityDetailsStatus.InProgress -> R.string.activity_status_in_progress
        ActivityDetailsStatus.Finished -> R.string.activity_status_finished
        ActivityDetailsStatus.Organizer -> R.string.activity_status_organizer
        ActivityDetailsStatus.Confirmed -> R.string.activity_participation_confirmed
        ActivityDetailsStatus.Waitlisted -> R.string.activity_participation_waitlisted
        ActivityDetailsStatus.Guest -> null
    }
    label?.let { Text(stringResource(it)) }

    val action = when (status) {
        ActivityDetailsStatus.Guest -> R.string.activity_join
        ActivityDetailsStatus.Confirmed -> R.string.activity_leave
        ActivityDetailsStatus.Waitlisted -> R.string.activity_leave_waitlist
        else -> null
    }
    if (action != null && isSignedIn) {
        Button(
            onClick = onParticipationClick,
            enabled = !state.isBusy && !state.hasRefreshError,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val text = if (state.isBusy) R.string.activity_participation_updating else action
            Text(stringResource(text))
        }
    }
    state.participationError?.let { error ->
        val message = when (error) {
            ActivityResult.Error.ScheduleConflict -> R.string.activity_participation_schedule_conflict
            ActivityResult.Error.AlreadyRegistered -> R.string.activity_participation_already_registered
            ActivityResult.Error.ActivityStarted -> R.string.activity_participation_started
            ActivityResult.Error.ActivityCancelled -> R.string.activity_participation_cancelled
            else -> R.string.activity_participation_error
        }
        Text(stringResource(message), color = MaterialTheme.colorScheme.error)
    }
    if (state.hasRefreshError) {
        Text(
            text = stringResource(R.string.activity_details_refresh_error),
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
internal fun ParticipationConfirmationDialog(
    dialog: ActivityParticipationDialog,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val message = when (dialog) {
        ActivityParticipationDialog.JoinWaitlist -> R.string.activity_join_waitlist_message
        ActivityParticipationDialog.LeaveActivity -> R.string.activity_leave_message
        ActivityParticipationDialog.LeaveWaitlist -> R.string.activity_leave_waitlist_message
    }
    val action = when (dialog) {
        ActivityParticipationDialog.JoinWaitlist -> R.string.activity_join_waitlist
        ActivityParticipationDialog.LeaveActivity -> R.string.activity_leave
        ActivityParticipationDialog.LeaveWaitlist -> R.string.activity_leave_waitlist
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(action)) },
        text = { Text(stringResource(message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.activity_participation_dismiss)) }
        },
    )
}
