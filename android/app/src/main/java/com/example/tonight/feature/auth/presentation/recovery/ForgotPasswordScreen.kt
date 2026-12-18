package com.example.tonight.feature.auth.presentation.recovery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthCard
import com.example.tonight.feature.auth.presentation.components.AuthEmailField
import com.example.tonight.feature.auth.presentation.components.AuthLayout
import com.example.tonight.ui.components.BackButtonRow
import com.example.tonight.ui.components.PrimaryButton

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    onCodeSent: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PasswordRecoveryViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val back = { if (!viewModel.uiState.value.isBusy) onBack() }
    BackHandler(onBack = back)

    LaunchedEffect(viewModel) {
        viewModel.openForm.collect { onCodeSent(it) }
    }

    ForgotPasswordContent(
        state = state,
        onEmailChanged = { viewModel.processCommand(PasswordRecoveryCommand.OnEmailChanged(it)) },
        onSubmit = { viewModel.processCommand(PasswordRecoveryCommand.RequestCode) },
        onBack = back,
        modifier = modifier
    )
}

@Composable
private fun ForgotPasswordContent(
    state: PasswordRecoveryUiState,
    onEmailChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val errorMessage = when (state.emailError) {
        RecoveryFieldError.Required -> stringResource(R.string.empty_input)
        RecoveryFieldError.Invalid -> stringResource(R.string.auth_email_invalid)
        else -> null
    }
    val submit = {
        focusManager.clearFocus()
        onSubmit()
    }

    Box(modifier) {
        AuthLayout(
            modifier = Modifier.pointerInput(focusManager) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
        ) {
            AuthCard(title = stringResource(R.string.auth_forgot_password)) {
                Text(
                    text = stringResource(R.string.auth_forgot_password_description),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                AuthEmailField(
                    value = state.email,
                    onValueChange = onEmailChanged,
                    errorMessage = errorMessage,
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )

                RecoveryRequestError(state.requestError, sendingCode = true)
                Spacer(Modifier.height(18.dp))

                PrimaryButton(
                    text = stringResource(
                        if (state.isSending) R.string.auth_registration_sending else R.string.auth_recovery_get_code,
                    ),
                    onClick = submit,
                    enabled = !state.isBusy
                )
            }
        }

        BackButtonRow(
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )
    }
}
