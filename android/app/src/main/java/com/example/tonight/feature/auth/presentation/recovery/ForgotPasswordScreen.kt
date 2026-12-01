package com.example.tonight.feature.auth.presentation.recovery

import android.widget.Toast
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthBackButton
import com.example.tonight.feature.auth.presentation.components.AuthCard
import com.example.tonight.feature.auth.presentation.components.AuthEmailField
import com.example.tonight.feature.auth.presentation.components.AuthLayout
import com.example.tonight.feature.auth.presentation.components.AuthPrimaryButton
import com.example.tonight.ui.theme.TonightTheme

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = hiltViewModel(),
    onSendCodeUnavailable: ((email: String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sendCodeUnavailable by rememberUpdatedState(onSendCodeUnavailable)

    LaunchedEffect(viewModel, context) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ForgotPasswordUiEffect.SendCodeUnavailable -> {
                    sendCodeUnavailable?.invoke(effect.email)
                        ?: Toast.makeText(context, R.string.auth_recovery_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    ForgotPasswordContent(
        state = state,
        onCommand = viewModel::processCommand,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
private fun ForgotPasswordContent(
    state: ForgotPasswordUiState,
    onCommand: (ForgotPasswordUiCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val errorMessage = when (state.emailError) {
        ForgotPasswordEmailError.REQUIRED -> stringResource(R.string.empty_input)
        ForgotPasswordEmailError.INVALID_FORMAT -> stringResource(R.string.auth_email_invalid)
        null -> null
    }
    val submit = {
        focusManager.clearFocus()
        onCommand(ForgotPasswordUiCommand.Submit)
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
                    onValueChange = { onCommand(ForgotPasswordUiCommand.InputEmail(it)) },
                    errorMessage = errorMessage,
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )

                Spacer(Modifier.height(18.dp))

                AuthPrimaryButton(
                    text = stringResource(R.string.auth_recovery_get_code),
                    onClick = submit
                )
            }
        }

        AuthBackButton(
            onBack = onBack,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, end = 16.dp)
        )
    }
}
