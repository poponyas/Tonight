package com.example.tonight.feature.feed.presentation.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityParticipant
import com.example.tonight.feature.profile.presentation.components.ProfileAvatar
import com.example.tonight.ui.components.CategoryIllustration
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
    onLoadParticipants: () -> Unit,
    onParticipationClick: () -> Unit,
    onConfirmParticipationChange: () -> Unit,
    onDismissParticipationDialog: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBackIos,
                    contentDescription = stringResource(R.string.auth_code_back),
                )
            }
            if (state is ActivityDetailsUiState.Content) {
                IconButton(onClick = onRefresh, enabled = !state.isBusy) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        Icon(Icons.Default.Refresh, stringResource(R.string.activity_details_refresh))
                    }
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (state) {
                ActivityDetailsUiState.Loading -> CircularProgressIndicator()
                ActivityDetailsUiState.NotFound -> Text(stringResource(R.string.activity_details_not_found))
                ActivityDetailsUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.activity_details_load_error))
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.feed_retry))
                    }
                }
                is ActivityDetailsUiState.Content -> {
                    val status = activityDetailsStatus(state.details, currentUserId)
                    ActivityDetailsContent(
                        state = state,
                        status = status,
                        participants = participants,
                        currentUserId = currentUserId,
                        onLoadParticipants = onLoadParticipants,
                        onParticipationClick = onParticipationClick,
                    )
                    val dialog = state.participationDialog
                    if (dialog != null) {
                        if (status.allowsParticipation && currentUserId != null) {
                            ParticipationConfirmationDialog(
                                dialog = dialog,
                                onConfirm = onConfirmParticipationChange,
                                onDismiss = onDismissParticipationDialog,
                            )
                        } else {
                            LaunchedEffect(dialog) { onDismissParticipationDialog() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun activityDetailsStatus(details: ActivityDetails, userId: UUID?): ActivityDetailsStatus {
    val start = details.startsAt.toInstant()
    val end = details.endInstant
    val now by produceState(Instant.now(), start, end) {
        value = Instant.now()
        for (boundary in listOf(start, end)) {
            if (boundary.isAfter(value)) {
                delay((boundary.toEpochMilli() - Instant.now().toEpochMilli() + 1).coerceAtLeast(1))
                value = Instant.now()
            }
        }
    }
    return details.statusFor(userId, now)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityDetailsContent(
    state: ActivityDetailsUiState.Content,
    status: ActivityDetailsStatus,
    participants: ActivityParticipantsUiState,
    currentUserId: UUID?,
    onLoadParticipants: () -> Unit,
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

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIllustration(
            categoryName = details.categoryName,
            modifier = Modifier.size(160.dp).align(Alignment.CenterHorizontally),
        )
        Text(details.title, style = MaterialTheme.typography.headlineSmall)
        Text(details.categoryName)
        Text(
            if (endLabel == null) startLabel
            else stringResource(R.string.activity_details_time_range, startLabel, endLabel),
        )
        Text(details.cityName)
        Text(details.locationText)
        details.description?.takeIf { it.isNotBlank() }?.let { description ->
            Text(description)
        }
        Text(stringResource(R.string.activity_card_places, details.availablePlaces, details.capacity))
        ParticipationActions(state, status, currentUserId != null, onParticipationClick)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.activity_participants_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (participants.items.isNotEmpty()) {
                TextButton(onClick = { showParticipants = true }) {
                    Text(stringResource(R.string.activity_participants_all))
                }
            }
        }
        if (participants.items.isEmpty()) {
            ParticipantsPageStatus(participants, onLoadParticipants)
        } else {
            participants.items.take(3).forEach {
                ParticipantRow(it, details.organizerId, currentUserId)
            }
        }
    }

    if (showParticipants) {
        ModalBottomSheet(onDismissRequest = { showParticipants = false }) {
            Text(
                stringResource(R.string.activity_participants_title),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.65f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(participants.items, key = { it.userId.toString() }) {
                    ParticipantRow(it, details.organizerId, currentUserId)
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
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(
            displayName = participant.displayName,
            imageSource = participant.avatarUrl,
            initialStyle = MaterialTheme.typography.labelLarge,
            modifier = Modifier.size(40.dp),
            initials = participant.displayName.trim().split(Regex("\\s+"))
                .take(2).joinToString("") { it.take(1).uppercase() },
        )
        Column {
            Text(participant.displayName)
            if (participant.userId == organizerId) {
                Text(
                    stringResource(R.string.activity_participant_organizer),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (participant.userId == currentUserId) {
                Text(
                    stringResource(R.string.activity_participant_you),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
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
