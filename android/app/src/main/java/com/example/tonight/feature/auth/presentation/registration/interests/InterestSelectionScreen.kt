package com.example.tonight.feature.auth.presentation.registration.interests

import com.example.tonight.feature.catalog.presentation.interests.InterestCatalog
import com.example.tonight.feature.catalog.presentation.interests.InterestConnectionError
import com.example.tonight.feature.catalog.presentation.interests.InterestSelectionCommand
import com.example.tonight.feature.catalog.presentation.interests.InterestSelectionUiState
import com.example.tonight.feature.catalog.presentation.interests.InterestSelectionViewModel
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import com.example.tonight.feature.auth.domain.result.CompleteRegistrationResult.Error
import com.example.tonight.ui.components.BackButtonRow
import com.example.tonight.ui.components.PrimaryButton
import com.example.tonight.ui.components.StepHeader

@Composable
fun InterestSelectionScreen(
    onBack: () -> Unit,
    onFinish: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InterestSelectionViewModel = hiltViewModel(),
    completion: RegistrationCompletionUiState,
    onRestartRegistration: () -> Unit,
    onLogin: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(enabled = completion.isSubmitting) {}
    InterestSelectionContent(
        state = state,
        onCommand = { if (!completion.isSubmitting) viewModel.processCommand(it) },
        onBack = onBack,
        onFinish = onFinish,
        modifier = modifier,
        completion = completion,
        onRestartRegistration = onRestartRegistration,
        onLogin = onLogin,
    )
}

@Composable
private fun InterestSelectionContent(
    state: InterestSelectionUiState,
    onCommand: (InterestSelectionCommand) -> Unit,
    onBack: () -> Unit,
    onFinish: (Set<Long>) -> Unit,
    completion: RegistrationCompletionUiState,
    onRestartRegistration: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showConnectionError = state.categoriesError == CatalogResult.Error.Connection
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .fillMaxSize(),
            ) {
                BackButtonRow(
                    onBack = { if (!completion.isSubmitting) onBack() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 440.dp)
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(
                                if (showConnectionError) Modifier
                                else Modifier.verticalScroll(rememberScrollState())
                            ),
                    ) {
                        Spacer(Modifier.height(16.dp))
                        StepHeader(
                            title = stringResource(R.string.auth_interest_selection_title),
                            description = stringResource(R.string.auth_interest_selection_description),
                        )
                        Spacer(Modifier.height(24.dp))
                        if (showConnectionError) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    InterestConnectionError(
                                        title = stringResource(R.string.auth_interest_selection_categories_error),
                                        onRetry = { onCommand(InterestSelectionCommand.RetryCategories) },
                                    )
                                }
                            }
                        } else {
                            InterestCatalog(state = state, onCommand = onCommand)
                        }
                    }
                    RegistrationCompletionError(
                        completion.error,
                        onBack,
                        onRestartRegistration,
                        onLogin
                    )
                    PrimaryButton(
                        text = stringResource(
                            if (completion.isSubmitting) R.string.auth_registration_finishing
                            else R.string.auth_interest_selection_finish,
                        ),
                        onClick = { onFinish(state.selectedInterestIds) },
                        enabled = state.canFinish && completion.canSubmit,
                        modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RegistrationCompletionError(
    error: Error?,
    onBack: () -> Unit,
    onRestartRegistration: () -> Unit,
    onLogin: () -> Unit,
) {
    val message = when (error) {
        Error.InvalidRequest -> R.string.auth_registration_completion_invalid_profile
        Error.InvalidCity -> R.string.auth_registration_completion_invalid_city
        Error.AttemptNotFound -> R.string.auth_code_attempt_not_found
        Error.AttemptExpired -> R.string.auth_code_attempt_expired
        Error.AlreadyCompleted, Error.EmailExists -> R.string.auth_registration_completion_account_exists
        Error.Storage -> R.string.auth_registration_session_storage_error
        Error.Connection -> R.string.auth_registration_connection_error
        Error.Server, Error.InvalidResponse -> R.string.auth_registration_completion_error
        null -> return
    }
    val action = when (error) {
        Error.InvalidCity -> R.string.auth_registration_completion_edit_profile to onBack
        Error.AttemptNotFound, Error.AttemptExpired -> R.string.auth_code_restart to onRestartRegistration
        Error.AlreadyCompleted, Error.EmailExists, Error.Storage -> R.string.auth_login_action to onLogin
        else -> null
    }
    Text(
        text = stringResource(message),
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
    )
    if (action != null) {
        TextButton(onClick = action.second, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(action.first))
        }
    }
}
