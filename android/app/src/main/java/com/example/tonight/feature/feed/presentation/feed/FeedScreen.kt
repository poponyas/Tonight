package com.example.tonight.feature.feed.presentation.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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

@Composable
internal fun FeedScreen(
    uiState: FeedUiState,
    onRetry: () -> Unit,
    onActivityClick: (Long) -> Unit,
    isLoggingOut: Boolean,
    errorMessage: String?,
    onLogout: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            when (uiState) {
                FeedUiState.Loading -> CircularProgressIndicator()
                FeedUiState.Empty -> Text(stringResource(R.string.feed_empty))
                FeedUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.feed_load_error))
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.feed_retry))
                    }
                }
                is FeedUiState.Content -> ActivityCard(
                    activity = uiState.activity,
                    onClick = {
                        onActivityClick(uiState.activity.id)
                    }
                )
            }
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                errorMessage?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                TextButton(onClick = onLogout, enabled = !isLoggingOut) {
                    val label = if (isLoggingOut) R.string.auth_logout_wait else R.string.auth_logout_action
                    Text(stringResource(label))
                }
            }
        }
    }
}
