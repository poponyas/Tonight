package com.example.tonight.feature.chat.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.chat.domain.model.MAX_CHAT_TEXT_LENGTH

@Composable
fun ChatComposer(
    state: ActivityChatUiState,
    onEditDraft: (String) -> Unit,
    onSend: () -> Unit,
    onReconnect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val overLimit = state.draft.trim().let { it.codePointCount(0, it.length) > MAX_CHAT_TEXT_LENGTH }
    val error = when {
        overLimit -> R.string.activity_chat_too_long
        else -> when (state.sendProblem) {
            SendProblem.Blocked -> R.string.activity_chat_blocked
            SendProblem.Invalid -> R.string.activity_chat_invalid
            SendProblem.Rejected -> R.string.activity_chat_rejected
            SendProblem.Unconfirmed -> R.string.activity_chat_unconfirmed
            null -> null
        }
    }
    HorizontalDivider(color = colors.outline)
    Surface(color = colors.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (state.status == ChatStatus.Reconnecting && state.messages.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.activity_chat_reconnecting),
                        Modifier.weight(1f),
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onReconnect) { Text(stringResource(R.string.feed_retry)) }
                }
            }
            if (error != null && !overLimit) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    color = colors.errorContainer,
                    contentColor = colors.error,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        stringResource(error),
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                OutlinedTextField(
                    value = state.draft,
                    onValueChange = onEditDraft,
                    modifier = Modifier.weight(1f),
                    readOnly = state.sending,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    placeholder = { Text(stringResource(R.string.activity_chat_input)) },
                    isError = overLimit,
                    supportingText = if (overLimit) {
                        { Text(stringResource(R.string.activity_chat_too_long)) }
                    } else null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceVariant,
                        unfocusedContainerColor = colors.surfaceVariant,
                    ),
                )
                FilledIconButton(
                    onClick = onSend,
                    enabled = state.canSend,
                    modifier = Modifier.align(Alignment.Top).padding(top = 4.dp).size(48.dp),
                ) {
                    if (state.sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.activity_chat_send))
                    }
                }
            }
        }
    }
}
