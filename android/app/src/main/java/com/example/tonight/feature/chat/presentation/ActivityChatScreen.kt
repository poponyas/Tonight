package com.example.tonight.feature.chat.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.chat.domain.MAX_CHAT_TEXT_LENGTH
import com.example.tonight.ui.theme.DarkGreen
import com.example.tonight.ui.theme.SoftGreen
import java.util.Locale
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
internal fun ActivityChatScreen(
    title: String,
    state: ActivityChatUiState,
    currentUserId: UUID?,
    onBack: () -> Unit,
    onReconnect: () -> Unit,
    onLoadOlder: () -> Unit,
    onLoadAuthor: (UUID) -> Unit,
    onEditDraft: (String) -> Unit,
    onSend: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val latest = state.messages.firstOrNull()
    val locale = Locale.forLanguageTag("ru-RU")
    val zone = ZoneId.systemDefault()
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMMM yyyy", locale) }
    val timeFormatter = remember(locale) { DateTimeFormatter.ofPattern("HH:mm", locale) }

    LaunchedEffect(latest?.id) {
        if (latest != null &&
            (latest.authorId == currentUserId || listState.firstVisibleItemIndex <= 1)
        ) {
            listState.scrollToItem(0)
        }
    }

    Surface(color = colors.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBackIos, stringResource(R.string.auth_code_back))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.activity_chat_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = colors.outline)

            if (state.status == ChatStatus.Forbidden || state.status == ChatStatus.Unauthorized) {
                val message = if (state.status == ChatStatus.Forbidden) R.string.activity_chat_forbidden else R.string.activity_chat_unauthorized
                Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    ChatLoadError(message)
                }
                return@Column
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (state.messages.isEmpty()) {
                    if (state.status == ChatStatus.Connecting) {
                        CircularProgressIndicator()
                    } else if (state.status == ChatStatus.Reconnecting) {
                        ChatLoadError(R.string.activity_chat_reconnecting, onReconnect)
                    } else if (state.status == ChatStatus.Connected) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Surface(color = SoftGreen, shape = CircleShape) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Chat,
                                    contentDescription = null,
                                    tint = DarkGreen,
                                    modifier = Modifier.padding(14.dp).size(28.dp),
                                )
                            }
                            Text(stringResource(R.string.activity_chat_empty), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(state.messages, key = { _, message -> message.id }) { index, message ->
                            val own = message.authorId == currentUserId
                            val time = message.createdAt.atZone(zone)
                            val nextDay = state.messages.getOrNull(index + 1)?.createdAt?.atZone(zone)?.toLocalDate()
                            if (!own) LaunchedEffect(message.authorId) { onLoadAuthor(message.authorId) }
                            Column(Modifier.fillMaxWidth()) {
                                if (time.toLocalDate() != nextDay && (nextDay != null || !state.hasOlder)) {
                                    Text(
                                        time.format(dateFormatter),
                                        Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
                                        color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                                MessageBubble(
                                    message = message.text,
                                    author = if (own) null else state.authorNames[message.authorId]
                                        ?: stringResource(R.string.activity_chat_participant),
                                    time = time.format(timeFormatter),
                                    own = own,
                                    modifier = Modifier.align(if (own) Alignment.End else Alignment.Start).widthIn(max = 300.dp),
                                )
                            }
                        }
                        if (state.hasOlder) {
                            item(key = "older") {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    if (state.loadingOlder) {
                                        CircularProgressIndicator(Modifier.padding(8.dp).size(22.dp), strokeWidth = 2.dp)
                                    } else if (state.olderFailed) {
                                        ChatLoadError(
                                            R.string.activity_chat_earlier_failed,
                                            onLoadOlder.takeIf { state.status == ChatStatus.Connected },
                                        )
                                    } else {
                                        TextButton(
                                            onClick = onLoadOlder,
                                            enabled = state.status == ChatStatus.Connected,
                                        ) {
                                            Text(stringResource(R.string.activity_chat_earlier))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            ChatComposer(state, onEditDraft, onSend, onReconnect)
        }
    }
}

@Composable
private fun ChatLoadError(message: Int, onRetry: (() -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(message),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.feed_retry)) }
        }
    }
}

@Composable
private fun MessageBubble(message: String, author: String?, time: String, own: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = if (own) SoftGreen else colors.surfaceVariant,
        shape = RoundedCornerShape(
            topStart = 16.dp, topEnd = 16.dp,
            bottomStart = if (own) 16.dp else 5.dp, bottomEnd = if (own) 5.dp else 16.dp,
        ),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (author != null) {
                Text(author, color = DarkGreen, style = MaterialTheme.typography.labelLarge)
            }
            Text(message, style = MaterialTheme.typography.bodyLarge)
            Text(
                time,
                Modifier.align(Alignment.End).padding(top = 2.dp),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun ChatComposer(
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
