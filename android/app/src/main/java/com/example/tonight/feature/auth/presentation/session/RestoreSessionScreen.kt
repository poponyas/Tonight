package com.example.tonight.feature.auth.presentation.session

import androidx.compose.foundation.layout.Arrangement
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
internal fun RestoreSessionScreen(state: AuthSessionUiState, onRetry: () -> Unit, onClearSession: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val error = state.restoreError
            if (error == null) {
                CircularProgressIndicator()
                Text(stringResource(R.string.auth_session_checking))
            } else {
                Text(
                    stringResource(R.string.auth_session_check_failed),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(stringResource(error.messageRes()), textAlign = TextAlign.Center)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.auth_session_retry)) }
                TextButton(onClick = onClearSession) {
                    Text(stringResource(R.string.auth_logout_action))
                }
            }
        }
    }
}
