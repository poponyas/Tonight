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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.model.ActivityParticipant
import com.example.tonight.feature.profile.presentation.components.ProfileAvatar
import com.example.tonight.ui.components.CategoryIllustration
import com.example.tonight.ui.theme.ScreenBackground
import com.example.tonight.ui.theme.FieldBackground
import com.example.tonight.ui.theme.SoftGreen
import com.example.tonight.ui.theme.DarkGreen
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
internal fun ActivityDetailsScreen(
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
) {
    val content = state as? ActivityDetailsUiState.Content
    val status = content?.let { activityDetailsStatus(it, currentUserId) }
    val isCancelling = content?.isCancelling == true
    BackHandler(enabled = isCancelling) {}

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack, enabled = !isCancelling) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBackIos,
                    contentDescription = stringResource(R.string.auth_code_back),
                )
            }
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
                ActivityDetailsUiState.NotFound -> Text(stringResource(R.string.activity_details_not_found), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                ActivityDetailsUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.activity_details_load_error), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleMedium)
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
                    if (state.showCancellationDialog) {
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
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val formatter = DateTimeFormatter.ofPattern(
        stringResource(R.string.activity_card_start_format),
        locale,
    )
    val startLabel = details.startsAt.atZoneSameInstant(zone).format(formatter)
    val endLabel = details.endsAt?.atZoneSameInstant(zone)?.format(formatter)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.hasRefreshError && status in listOf(ActivityDetailsStatus.Cancelled, ActivityDetailsStatus.InProgress, ActivityDetailsStatus.Finished)) {
                Text(stringResource(R.string.activity_details_refresh_error), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRefresh, enabled = !state.isBusy) { Text(stringResource(R.string.feed_retry)) }
            }
            CategoryIllustration(
                categoryName = details.categoryName,
                modifier = Modifier.size(190.dp).align(Alignment.CenterHorizontally),
            )
            Column {
                Text(details.categoryName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                Text(details.title, style = MaterialTheme.typography.headlineSmall)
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
        if (status !in listOf(ActivityDetailsStatus.Cancelled, ActivityDetailsStatus.InProgress, ActivityDetailsStatus.Finished)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                state.cancellationError?.let {
                    Text(stringResource(activityCancellationErrorMessage(it)), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error, textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                }
                ParticipationActions(state, status, currentUserId != null, onParticipationClick)
                if (state.hasRefreshError) {
                    TextButton(onClick = onRefresh, enabled = !state.isBusy) { Text(stringResource(R.string.feed_retry)) }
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

@Composable
private fun ParticipantRow(
    participant: ActivityParticipant,
    organizerId: UUID,
    currentUserId: UUID?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ParticipantAvatar(participant, Modifier.size(56.dp).clip(CircleShape).clickable(enabled = currentUserId != null && participant.userId != currentUserId, onClick = onClick))
        Text(participant.displayName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
            if (participant.userId == organizerId) {
                ParticipantBadge(stringResource(R.string.activity_participant_organizer), FieldBackground, MaterialTheme.colorScheme.onSurface)
            }
            if (participant.userId == currentUserId) {
                ParticipantBadge(stringResource(R.string.activity_participant_you), SoftGreen, DarkGreen)
            }
        }
    }
}

@Composable
private fun ParticipantBadge(label: String, background: androidx.compose.ui.graphics.Color, textColor: androidx.compose.ui.graphics.Color) {
    Surface(shape = RoundedCornerShape(50), color = background, contentColor = textColor) {
        Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ParticipantAvatar(participant: ActivityParticipant, modifier: Modifier = Modifier) {
    ProfileAvatar(
        displayName = participant.displayName,
        imageSource = participant.avatarUrl,
        initialStyle = MaterialTheme.typography.labelLarge,
        modifier = modifier.semantics { contentDescription = participant.displayName },
        initials = participant.displayName.trim().split(Regex("\\s+"))
            .take(2).joinToString("") { it.take(1).uppercase() },
    )
}

@Composable
private fun ParticipantsPageStatus(
    state: ActivityParticipantsUiState,
    onLoad: () -> Unit,
) {
    when {
        state.isLoading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
        state.hasError -> Column {
            Text(stringResource(R.string.activity_participants_error))
            TextButton(onClick = onLoad) {
                Text(stringResource(R.string.feed_retry))
            }
        }
        state.items.isEmpty() && state.nextOffset == null ->
            Text(stringResource(R.string.activity_participants_empty))
        state.nextOffset != null -> TextButton(onClick = onLoad) {
            Text(stringResource(R.string.activity_participants_more))
        }
    }
}
