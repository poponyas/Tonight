package com.example.tonight.feature.auth.presentation.login

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthCard
import com.example.tonight.feature.auth.presentation.components.AuthEmailField
import com.example.tonight.feature.auth.presentation.components.AuthLayout
import com.example.tonight.feature.auth.presentation.components.AuthPasswordField
import com.example.tonight.feature.auth.presentation.session.messageRes
import com.example.tonight.ui.components.PrimaryButton
import com.example.tonight.ui.components.TextAction

@Composable
fun LoginScreen(
    onForgotPassword: () -> Unit,
    onSignUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    LoginContent(
        state = state,
        onCommand = viewModel::processCommand,
        onLogin = {
            focusManager.clearFocus()
            viewModel.processCommand(LoginUiCommand.Submit)
        },
        onForgotPassword = onForgotPassword,
        onSignUp = {
            viewModel.processCommand(LoginUiCommand.ResetForm)
            onSignUp()
        },
        modifier = modifier
    )
}

@Composable
private fun LoginContent(
    state: LoginUiState,
    onCommand: (LoginUiCommand) -> Unit,
    onLogin: () -> Unit,
    onForgotPassword: () -> Unit,
    onSignUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emailError = when (state.emailError) {
        LoginEmailError.REQUIRED -> stringResource(R.string.empty_input)
        LoginEmailError.INVALID_FORMAT -> stringResource(R.string.auth_email_invalid)
        null -> null
    }
    val passwordError = if (state.passwordError) stringResource(R.string.empty_input) else null

    val focusManager = LocalFocusManager.current

    AuthLayout(
        modifier = modifier.pointerInput(focusManager) {
            detectTapGestures(
                onTap = { focusManager.clearFocus() }
            )
        }
    ) {
        AuthCard(title = stringResource(R.string.auth_login_title)) {
            AuthEmailField(
                value = state.email,
                onValueChange = { onCommand(LoginUiCommand.InputEmail(it)) },
                errorMessage = emailError,
                imeAction = ImeAction.Next,
            )

            Spacer(Modifier.height(14.dp))

            AuthPasswordField(
                value = state.password,
                onValueChange = { onCommand(LoginUiCommand.InputPassword(it)) },
                errorMessage = passwordError,
                keyboardActions = KeyboardActions(onDone = { onLogin() }),
            )

            TextAction(
                text = stringResource(R.string.auth_forgot_password),
                onClick = onForgotPassword,
                modifier = Modifier.align(Alignment.End),
                enabled = !state.isSubmitting,
            )

            state.submissionError?.let { error ->
                Text(
                    text = stringResource(error.messageRes()),
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(8.dp))

            PrimaryButton(
                text = stringResource(if (state.isSubmitting) R.string.auth_login_wait else R.string.auth_login_action),
                onClick = onLogin,
                enabled = !state.isSubmitting,
            )
        }

        Spacer(Modifier.height(12.dp))

        FlowRow {
            Text(
                text = stringResource(R.string.auth_sign_up_prompt),
                modifier = Modifier.align(Alignment.CenterVertically),
                style = MaterialTheme.typography.bodyMedium
            )
            TextAction(
                text = stringResource(R.string.auth_sign_up_action),
                onClick = onSignUp,
                enabled = !state.isSubmitting,
            )
        }
    }
}
