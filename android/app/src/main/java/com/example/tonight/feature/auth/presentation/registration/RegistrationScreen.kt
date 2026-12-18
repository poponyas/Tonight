package com.example.tonight.feature.auth.presentation.registration

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.result.StartRegistrationResult.Error
import com.example.tonight.feature.auth.presentation.components.AuthCard
import com.example.tonight.feature.auth.presentation.components.AuthEmailField
import com.example.tonight.feature.auth.presentation.components.AuthLayout
import com.example.tonight.feature.auth.presentation.components.AuthPasswordField
import com.example.tonight.ui.components.PrimaryButton
import com.example.tonight.ui.components.TextAction

@Composable
fun RegistrationScreen(
    onCodeSent: () -> Unit,
    onLogin: () -> Unit,
    viewModel: RegistrationViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                RegistrationUiEffect.CodeSent -> onCodeSent()
            }
        }
    }

    RegistrationContent(
        state = state,
        onCommand = viewModel::processCommand,
        onSignUp = {
            focusManager.clearFocus()
            viewModel.processCommand(RegistrationUiCommand.Submit)
        },
        onLogin = onLogin,
        modifier = modifier
    )
}

@Composable
private fun RegistrationContent(
    state: RegistrationUiState,
    onCommand: (RegistrationUiCommand) -> Unit,
    onSignUp: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emailError = emailErrorText(state.emailError)
    val submissionError = submissionErrorText(state.submissionError)

    val focusManager = LocalFocusManager.current

    AuthLayout(
        modifier = modifier.pointerInput(focusManager) {
            detectTapGestures(
                onTap = { focusManager.clearFocus() }
            )
        }
    ) {
        AuthCard(title = stringResource(R.string.auth_registration_title)) {
            AuthEmailField(
                value = state.email,
                onValueChange = { onCommand(RegistrationUiCommand.InputEmail(it)) },
                errorMessage = emailError,
                imeAction = ImeAction.Next,
            )

            Spacer(Modifier.height(14.dp))

            AuthPasswordField(
                value = state.passwordFirst,
                onValueChange = { onCommand(RegistrationUiCommand.InputFirstPassword(it)) },
                errorMessage = passwordErrorText(state.passwordFirstError),
                imeAction = ImeAction.Next,
            )

            Spacer(Modifier.height(14.dp))

            AuthPasswordField(
                value = state.passwordSecond,
                onValueChange = { onCommand(RegistrationUiCommand.InputSecondPassword(it)) },
                errorMessage = passwordErrorText(state.passwordSecondError),
                keyboardActions = KeyboardActions(onDone = { onSignUp() }),
                label = stringResource(R.string.auth_password_confirmation_label),
                placeholder = stringResource(R.string.auth_password_confirmation_placeholder)
            )

            if (submissionError != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = submissionError,
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(28.dp))
            PrimaryButton(
                text = stringResource(
                    if (state.isSubmitting) R.string.auth_registration_sending else R.string.auth_registration_get_code,
                ),
                onClick = onSignUp,
                enabled = !state.isSubmitting,
            )
        }

        Spacer(Modifier.height(12.dp))

        FlowRow {
            Text(
                text = stringResource(R.string.auth_registration_login_prompt),
                modifier = Modifier.align(Alignment.CenterVertically),
                style = MaterialTheme.typography.bodyMedium
            )
            TextAction(
                text = stringResource(R.string.auth_login_action),
                onClick = onLogin
            )
        }
    }
}

@Composable
private fun emailErrorText(error: RegistrationEmailError?): String? =
    when (error) {
        RegistrationEmailError.REQUIRED ->
            stringResource(R.string.empty_input)

        RegistrationEmailError.INVALID_FORMAT ->
            stringResource(R.string.auth_email_invalid)

        RegistrationEmailError.EMPLOYED ->
            stringResource(R.string.auth_email_employed)

        null -> null
    }

@Composable
private fun passwordErrorText(error: RegistrationPasswordError?): String? =
    when (error) {
        RegistrationPasswordError.REQUIRED ->
            stringResource(R.string.empty_input)

        RegistrationPasswordError.TOO_SHORT ->
            stringResource(R.string.auth_password_min_length, MIN_PASSWORD_LENGTH)

        RegistrationPasswordError.MISMATCH ->
            stringResource(R.string.auth_password_mismatch)

        null -> null
    }

@Composable
private fun submissionErrorText(error: Error?): String? =
    when (error) {
        Error.TooSoon ->
            stringResource(R.string.auth_registration_send_too_soon)

        Error.Connection ->
            stringResource(R.string.auth_registration_connection_error)

        Error.Server ->
            stringResource(R.string.auth_registration_send_error)

        Error.InvalidRequest, Error.InvalidResponse ->
            stringResource(R.string.auth_registration_request_error)

        Error.InvalidEmail,
        Error.InvalidPassword,
        Error.EmailExists,
        null -> null
    }
