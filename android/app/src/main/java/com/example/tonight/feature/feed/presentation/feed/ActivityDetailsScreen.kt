package com.example.tonight.feature.feed.presentation.feed

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.ui.components.CategoryIllustration
import com.example.tonight.ui.components.ScreenBackButton
import com.example.tonight.ui.components.ScreenTitle
import com.example.tonight.ui.theme.DarkGreen
import com.example.tonight.ui.theme.ScreenBackground
import com.example.tonight.ui.theme.SoftGreen
import kotlinx.coroutines.delay
import java.time.Instant
import java.util.UUID

@Composable
fun ActivityDetailsScreen(
    state: ActivityDetailsUiState,
    participants: ActivityParticipantsUiState,
    currentUserId: UUID?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenChat: (Long, String) -> Unit,
    onOpenProfile: (UUID) -> Unit,
    onLoadParticipants: () -> Unit,
    onParticipationClick: () -> Unit,
    onConfirmParticipationChange: () -> Unit,
    onDismissParticipationDialog: () -> Unit,
    onRequestCancellation: () -> Unit,
    onConfirmCancellation: () -> Unit,
    onDismissCancellation: () -> Unit,
    onExpireCancellation: () -> Unit,
) {
    val content = state as? ActivityDetailsUiState.Content
    val status = content?.let { activityDetailsStatus(it, currentUserId) }
    val blockBack = content?.isBusy == true
    BackHandler(enabled = blockBack) {}

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            ScreenBackButton(onBack = onBack, enabled = !blockBack)
            if (content != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!content.cancellationConfirmed && content.details.canOpenChat(currentUserId)) {
                        TextButton(
                            onClick = { onOpenChat(content.details.id, content.details.title) },
                            enabled = !content.isBusy,
                            colors = ButtonDefaults.textButtonColors(containerColor = SoftGreen, contentColor = DarkGreen),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(19.dp))
                                Text(stringResource(R.string.activity_chat_title), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    if (status == ActivityDetailsStatus.Organizer) {
                        ActivityOrganizerMenu(
                            enabled = !content.isBusy && !content.hasRefreshError,
                            onCancelActivity = onRequestCancellation,
                        )
                    }
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (state) {
                ActivityDetailsUiState.Loading -> CircularProgressIndicator()
                ActivityDetailsUiState.NotFound -> Text(stringResource(R.string.activity_details_not_found), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                ActivityDetailsUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.activity_details_load_error), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.feed_retry))
                    }
                }
                is ActivityDetailsUiState.Content -> {
                    val detailsStatus = checkNotNull(status)
                    ActivityDetailsContent(
                        state = state,
                        status = detailsStatus,
                        participants = participants,
                        currentUserId = currentUserId,
                        onEdit = { onEdit(state.details.id) },
                        onOpenProfile = onOpenProfile,
                        onLoadParticipants = onLoadParticipants,
                        onRefresh = onRefresh,
                        onParticipationClick = onParticipationClick,
                    )
                    val dialog = state.participationDialog
                    if (dialog != null) {
                        if (detailsStatus.allowsParticipation && currentUserId != null) {
                            ParticipationConfirmationDialog(
                                dialog = dialog,
                                onConfirm = onConfirmParticipationChange,
                                onDismiss = onDismissParticipationDialog,
                            )
                        } else {
                            LaunchedEffect(dialog) { onDismissParticipationDialog() }
                        }
                    }
                    if (state.showCancellationDialog && detailsStatus != ActivityDetailsStatus.Organizer) {
                        LaunchedEffect(Unit) { onExpireCancellation() }
                    } else if (state.showCancellationDialog) {
                        ActivityCancellationDialog(
                            title = state.details.title,
                            onConfirm = onConfirmCancellation,
                            onDismiss = onDismissCancellation,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun activityDetailsStatus(state: ActivityDetailsUiState.Content, userId: UUID?): ActivityDetailsStatus {
    val start = state.details.startsAt.toInstant()
    val end = state.details.endInstant
    val now by produceState(Instant.now(), start, end) {
        value = Instant.now()
        for (boundary in listOf(start, end)) {
            if (boundary.isAfter(value)) {
                delay((boundary.toEpochMilli() - Instant.now().toEpochMilli() + 1).coerceAtLeast(1))
                value = Instant.now()
            }
        }
    }
    return state.statusFor(userId, now)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActivityDetailsContent(
    state: ActivityDetailsUiState.Content,
    status: ActivityDetailsStatus,
    participants: ActivityParticipantsUiState,
    currentUserId: UUID?,
    onEdit: () -> Unit,
    onOpenProfile: (UUID) -> Unit,
    onLoadParticipants: () -> Unit,
    onRefresh: () -> Unit,
    onParticipationClick: () -> Unit,
) {
    val details = state.details
    var showParticipants by rememberSaveable { mutableStateOf(false) }
    val startLabel = activityStartLabel(details.startsAt)
    val endLabel = details.endsAt?.let { activityStartLabel(it) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.hasRefreshError && status in listOf(ActivityDetailsStatus.Cancelled, ActivityDetailsStatus.InProgress, ActivityDetailsStatus.Finished)) {
                Text(stringResource(R.string.activity_details_refresh_error), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRefresh, enabled = !state.isBusy, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.feed_retry)) }
            }
            CategoryIllustration(
                categoryName = details.categoryName,
                modifier = Modifier.size(190.dp).align(Alignment.CenterHorizontally),
            )
            Column {
                Text(details.categoryName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                ScreenTitle(details.title)
            }
            val lifecycleLabel = when (status) {
                ActivityDetailsStatus.Cancelled -> R.string.activity_status_cancelled
                ActivityDetailsStatus.InProgress -> R.string.activity_status_in_progress
                ActivityDetailsStatus.Finished -> R.string.activity_status_finished
                else -> null
            }
            lifecycleLabel?.let { label ->
                Surface(
                    color = if (status == ActivityDetailsStatus.Cancelled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(stringResource(label), Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CalendarToday, null, modifier = Modifier.size(20.dp))
                Text(if (endLabel == null) startLabel else stringResource(R.string.activity_details_time_range, startLabel, endLabel))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocationOn, null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.activity_details_location, details.cityName, details.locationText))
            }
            if (status !in listOf(ActivityDetailsStatus.Cancelled, ActivityDetailsStatus.InProgress, ActivityDetailsStatus.Finished)) {
                ActivityPlaces(details.availablePlaces, details.capacity)
            }
            if (details.interests.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.activity_form_interests), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        details.interests.forEach { interest ->
                            Surface(shape = RoundedCornerShape(50), color = SoftGreen, contentColor = DarkGreen) {
                                Text(interest.name, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            details.description?.takeIf { it.isNotBlank() }?.let { description ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.activity_details_about), style = MaterialTheme.typography.titleMedium)
                    Text(description, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (status != ActivityDetailsStatus.Cancelled) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.activity_participants_title), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (participants.items.isNotEmpty()) {
                        TextButton(onClick = { showParticipants = true }) { Text(stringResource(R.string.activity_participants_all)) }
                    }
                }
                if (participants.items.isEmpty()) {
                    ParticipantsPageStatus(participants, onLoadParticipants)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        participants.items.take(3).forEach { participant ->
                            ParticipantAvatar(participant, Modifier.size(56.dp).clip(CircleShape).clickable(enabled = currentUserId != null && participant.userId != currentUserId) { onOpenProfile(participant.userId) })
                        }
                    }
                }
            }
        }
        state.cancellationError?.let {
            Text(
                text = stringResource(activityCancellationErrorMessage(it)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (status !in listOf(ActivityDetailsStatus.Cancelled, ActivityDetailsStatus.InProgress, ActivityDetailsStatus.Finished)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {

                ParticipationActions(state, status, currentUserId != null, onParticipationClick)
                if (state.hasRefreshError) {
                    TextButton(onClick = onRefresh, enabled = !state.isBusy, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.feed_retry)) }
                }
                if (status == ActivityDetailsStatus.Organizer) {
                    Button(onClick = onEdit, enabled = !state.isBusy && !state.hasRefreshError, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(12.dp)) {
                        Text(stringResource(R.string.activity_edit), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showParticipants && status != ActivityDetailsStatus.Cancelled) {
        ModalBottomSheet(onDismissRequest = { showParticipants = false }, containerColor = ScreenBackground, tonalElevation = 0.dp) {
            Row(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.activity_participants_title), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { showParticipants = false }) { Icon(Icons.Default.Close, stringResource(R.string.activity_participants_close)) }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(participants.items, key = { it.userId.toString() }) {
                    ParticipantRow(it, details.organizerId, currentUserId) { onOpenProfile(it.userId) }
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp, top = 12.dp), color = MaterialTheme.colorScheme.outline)
                }
                item {
                    ParticipantsPageStatus(participants, onLoadParticipants)
                }
            }
        }
    }
}
