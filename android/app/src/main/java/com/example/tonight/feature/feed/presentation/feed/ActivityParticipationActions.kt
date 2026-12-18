package com.example.tonight.feature.feed.presentation.feed

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.ui.components.ConfirmationDialog

@Composable
fun ParticipationActions(
    state: ActivityDetailsUiState.Content,
    status: ActivityDetailsStatus,
    isSignedIn: Boolean,
    onParticipationClick: () -> Unit,
) {
    val label = when (status) {
        ActivityDetailsStatus.Cancelled -> null
        ActivityDetailsStatus.InProgress -> null
        ActivityDetailsStatus.Finished -> null
        ActivityDetailsStatus.Organizer -> R.string.activity_status_organizer
        ActivityDetailsStatus.Confirmed -> R.string.activity_participation_confirmed
        ActivityDetailsStatus.Waitlisted -> R.string.activity_participation_waitlisted
        ActivityDetailsStatus.Guest -> null
    }
    label?.let {
        Text(stringResource(it), modifier = Modifier.padding(bottom = if (status == ActivityDetailsStatus.Organizer) 8.dp else 0.dp))
    }

    val action = when (status) {
        ActivityDetailsStatus.Guest -> if (state.details.availablePlaces > 0) R.string.activity_join else R.string.activity_join_waitlist
        ActivityDetailsStatus.Confirmed -> R.string.activity_leave
        ActivityDetailsStatus.Waitlisted -> R.string.activity_leave_waitlist
        else -> null
    }
    state.participationError?.let { error ->
        val message = when (error) {
            ActivityResult.Error.ScheduleConflict -> R.string.activity_participation_schedule_conflict
            ActivityResult.Error.AlreadyRegistered -> R.string.activity_participation_already_registered
            ActivityResult.Error.ActivityStarted -> R.string.activity_participation_started
            ActivityResult.Error.ActivityCancelled -> R.string.activity_participation_cancelled
            else -> R.string.activity_participation_error
        }
        Text(stringResource(message), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
    if (state.hasRefreshError) {
        Text(
            text = stringResource(R.string.activity_details_refresh_error),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (action != null && isSignedIn) {
        val actionContent: @Composable () -> Unit = {
            val text = if (state.isBusy) R.string.activity_participation_updating else action
            Text(stringResource(text), style = MaterialTheme.typography.labelLarge)
        }
        if (status == ActivityDetailsStatus.Confirmed || status == ActivityDetailsStatus.Waitlisted) {
            TextButton(onClick = onParticipationClick, enabled = !state.isBusy && !state.hasRefreshError, content = { actionContent() })
        } else Button(
            onClick = onParticipationClick,
            enabled = !state.isBusy && !state.hasRefreshError,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            shape = RoundedCornerShape(12.dp),
        ) { actionContent() }
    }

}

@Composable
fun ParticipationConfirmationDialog(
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
    val title = when (dialog) {
        ActivityParticipationDialog.JoinWaitlist -> R.string.activity_join_waitlist_question
        ActivityParticipationDialog.LeaveActivity -> R.string.activity_leave_question
        ActivityParticipationDialog.LeaveWaitlist -> R.string.activity_leave_waitlist_question
    }
    val joining = dialog == ActivityParticipationDialog.JoinWaitlist
    ConfirmationDialog(
        title = stringResource(title),
        message = stringResource(message),
        confirmText = stringResource(action),
        dismissText = stringResource(if (joining) R.string.activity_dialog_back else R.string.activity_dialog_stay),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = !joining,
    )
}
