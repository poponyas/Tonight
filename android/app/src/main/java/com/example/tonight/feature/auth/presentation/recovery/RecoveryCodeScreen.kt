package com.example.tonight.feature.auth.presentation.recovery

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthCodeContent
import com.example.tonight.feature.auth.presentation.components.AuthTextAction
import com.example.tonight.ui.theme.TonightTheme

@Composable
fun RecoveryCodeScreen(
    email: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecoveryCodeViewModel = hiltViewModel(),
    onConfirmUnavailable: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val confirmUnavailable by rememberUpdatedState(onConfirmUnavailable)
    LaunchedEffect(viewModel, context) {
        viewModel.effects.collect { effect ->
            val onConfirm = confirmUnavailable
            if (effect == RecoveryCodeUiEffect.ConfirmUnavailable && onConfirm != null) {
                onConfirm()
                return@collect
            }
            val message = when (effect) {
                RecoveryCodeUiEffect.ConfirmUnavailable -> R.string.auth_code_confirm_unavailable
                RecoveryCodeUiEffect.ResendUnavailable -> R.string.auth_code_resend_unavailable
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    RecoveryCodeContent(
        email = email,
        state = state,
        onCommand = viewModel::processCommand,
        onBack = onBack,
        modifier = modifier,
        demoEnabled = onConfirmUnavailable != null,
    )
}

@Composable
private fun RecoveryCodeContent(
    email: String,
    state: RecoveryCodeUiState,
    onCommand: (RecoveryCodeUiCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    demoEnabled: Boolean = false,
) {
    val errorMessage = when (state.codeError) {
        RecoveryCodeError.EXPIRED -> stringResource(R.string.auth_code_expired)
        RecoveryCodeError.INVALID -> stringResource(R.string.auth_code_invalid)
        null -> null
    }

    AuthCodeContent(
        title = stringResource(R.string.auth_recovery_code_title),
        description = stringResource(
            if (demoEnabled) R.string.auth_demo_code_description else R.string.auth_recovery_code_description,
            email,
        ),
        code = state.code,
        resendSeconds = state.resendSeconds,
        errorMessage = errorMessage,
        isCodeInvalid = state.codeError == RecoveryCodeError.INVALID,
        canConfirm = state.canConfirm,
        onCodeChanged = { onCommand(RecoveryCodeUiCommand.InputCode(it)) },
        onConfirm = { onCommand(RecoveryCodeUiCommand.Confirm) },
        onResend = { onCommand(RecoveryCodeUiCommand.Resend) },
        onBack = onBack,
        modifier = modifier
    )
}
