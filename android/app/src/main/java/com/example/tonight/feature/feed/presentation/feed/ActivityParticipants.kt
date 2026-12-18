package com.example.tonight.feature.feed.presentation.feed

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.model.ActivityParticipant
import com.example.tonight.feature.profile.presentation.components.ProfileAvatar
import com.example.tonight.ui.theme.DarkGreen
import com.example.tonight.ui.theme.FieldBackground
import com.example.tonight.ui.theme.SoftGreen
import java.util.UUID

@Composable
fun ParticipantRow(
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
private fun ParticipantBadge(label: String, background: Color, textColor: Color) {
    Surface(shape = RoundedCornerShape(50), color = background, contentColor = textColor) {
        Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ParticipantAvatar(participant: ActivityParticipant, modifier: Modifier = Modifier) {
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
fun ParticipantsPageStatus(
    state: ActivityParticipantsUiState,
    onLoad: () -> Unit,
) {
    when {
        state.isLoading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
        state.hasError -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.activity_participants_error), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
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
