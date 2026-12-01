package com.example.tonight.feature.auth.presentation.registration

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthCard
import com.example.tonight.feature.auth.presentation.components.AuthEmailField
import com.example.tonight.feature.auth.presentation.components.AuthLayout
import com.example.tonight.feature.auth.presentation.components.AuthPasswordField
import com.example.tonight.feature.auth.presentation.components.AuthPrimaryButton
import com.example.tonight.feature.auth.presentation.components.AuthTextAction
import com.example.tonight.feature.auth.presentation.login.LoginEmailError
import com.example.tonight.feature.auth.presentation.login.LoginUiCommand
import com.example.tonight.feature.auth.presentation.login.LoginUiEffect
import com.example.tonight.feature.auth.presentation.login.LoginUiState
import com.example.tonight.feature.auth.presentation.login.LoginViewModel

@Composable
fun RegistrationScreen(
    onRegistrationUnavailable: (email: String) -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegistrationViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val registrationUnavailable by rememberUpdatedState(onRegistrationUnavailable)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RegistrationUiEffect.RegistrationUnavailable -> registrationUnavailable(effect.email)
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
    val emailError = when (state.emailError) {
        RegistrationEmailError.REQUIRED -> stringResource(R.string.empty_input)
        RegistrationEmailError.INVALID_FORMAT -> stringResource(R.string.auth_email_invalid)
        RegistrationEmailError.EMPLOYED -> stringResource(R.string.auth_email_employed)
        null -> null
    }
    val passwordFirstError = if (state.passwordFirstError) stringResource(R.string.empty_input) else null
    val passwordSecondError = if (state.passwordSecondError) stringResource(R.string.empty_input) else null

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
            )

            Spacer(Modifier.height(14.dp))

            AuthPasswordField(
                value = state.passwordFirst,
                onValueChange = { onCommand(RegistrationUiCommand.InputFirstPassword(it)) },
                errorMessage = passwordFirstError
            )

            Spacer(Modifier.height(14.dp))

            AuthPasswordField(
                value = state.passwordSecond,
                onValueChange = { onCommand(RegistrationUiCommand.InputSecondPassword(it)) },
                errorMessage = passwordSecondError,
                label = stringResource(R.string.auth_password_confirmation_label),
                placeholder = stringResource(R.string.auth_password_confirmation_placeholder)
            )

            Spacer(Modifier.height(28.dp))

            AuthPrimaryButton(text = stringResource(R.string.auth_registration_get_code), onClick = onSignUp)
        }

        Spacer(Modifier.height(12.dp))

        FlowRow {
            Text(
                text = stringResource(R.string.auth_registration_login_prompt),
                modifier = Modifier.align(Alignment.CenterVertically),
                style = MaterialTheme.typography.bodyMedium
            )
            AuthTextAction(
                text = stringResource(R.string.auth_login_action),
                onClick = onLogin
            )
        }
    }
}
