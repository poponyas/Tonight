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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthBackButton
import com.example.tonight.feature.auth.presentation.components.AuthCard
import com.example.tonight.feature.auth.presentation.components.AuthLayout
import com.example.tonight.feature.auth.presentation.components.AuthPasswordField
import com.example.tonight.feature.auth.presentation.components.AuthPrimaryButton
import com.example.tonight.ui.theme.TonightTheme

@Composable
fun NewPasswordScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NewPasswordViewModel = hiltViewModel(),
    onSaveUnavailable: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val saveUnavailable by rememberUpdatedState(onSaveUnavailable)

    LaunchedEffect(viewModel, context) {
        viewModel.effects.collect { effect ->
            when (effect) {
                NewPasswordUiEffect.SaveUnavailable -> {
                    saveUnavailable?.invoke()
                        ?: Toast.makeText(context, R.string.auth_new_password_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    NewPasswordContent(
        state = state,
        onCommand = viewModel::processCommand,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
private fun NewPasswordContent(
    state: NewPasswordUiState,
    onCommand: (NewPasswordUiCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onCommand(NewPasswordUiCommand.Submit)
    }

    Box(modifier) {
        AuthLayout(
            modifier = Modifier.pointerInput(focusManager) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
        ) {
            AuthCard(title = stringResource(R.string.auth_new_password_title)) {
                Text(
                    text = stringResource(R.string.auth_new_password_description),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                AuthPasswordField(
                    value = state.password,
                    onValueChange = { onCommand(NewPasswordUiCommand.InputPassword(it)) },
                    label = stringResource(R.string.auth_new_password_title),
                    errorMessage = newPasswordErrorMessage(state.passwordError),
                    imeAction = ImeAction.Next
                )

                Spacer(Modifier.height(14.dp))

                AuthPasswordField(
                    value = state.confirmation,
                    onValueChange = { onCommand(NewPasswordUiCommand.InputConfirmation(it)) },
                    label = stringResource(R.string.auth_new_password_confirm_label),
                    errorMessage = newPasswordErrorMessage(state.confirmationError),
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )

                Spacer(Modifier.height(28.dp))

                AuthPrimaryButton(
                    text = stringResource(R.string.auth_new_password_save),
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

@Composable
private fun newPasswordErrorMessage(error: NewPasswordFieldError?): String? = when (error) {
    NewPasswordFieldError.REQUIRED -> stringResource(R.string.empty_input)
    NewPasswordFieldError.TOO_SHORT -> stringResource(
        R.string.auth_new_password_min_length,
        MIN_NEW_PASSWORD_LENGTH
    )
    NewPasswordFieldError.MISMATCH -> stringResource(R.string.auth_new_password_mismatch)
    null -> null
}
