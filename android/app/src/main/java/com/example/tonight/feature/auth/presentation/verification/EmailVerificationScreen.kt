package com.example.tonight.feature.auth.presentation.verification

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthCodeContent

@Composable
fun EmailVerificationScreen(
    email: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EmailVerificationViewModel = hiltViewModel(),
    onConfirmUnavailable: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val confirmUnavailable by rememberUpdatedState(onConfirmUnavailable)
    LaunchedEffect(viewModel, context) {
        viewModel.effects.collect { effect ->
            val onConfirm = confirmUnavailable
            if (effect == EmailVerificationUiEffect.ConfirmUnavailable && onConfirm != null) {
                onConfirm()
                return@collect
            }
            val message = when (effect) {
                EmailVerificationUiEffect.ConfirmUnavailable -> R.string.auth_code_confirm_unavailable
                EmailVerificationUiEffect.ResendUnavailable -> R.string.auth_code_resend_unavailable
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val errorMessage = when (state.codeError) {
        EmailCodeError.EXPIRED -> stringResource(R.string.auth_code_expired)
        EmailCodeError.INVALID -> stringResource(R.string.auth_code_invalid)
        null -> null
    }

    AuthCodeContent(
        title = stringResource(R.string.auth_verify_email_title),
        description = stringResource(
            if (onConfirmUnavailable == null) R.string.auth_verify_email_description else R.string.auth_demo_code_description,
            email,
        ),
        code = state.code,
        resendSeconds = state.resendSeconds,
        errorMessage = errorMessage,
        isCodeInvalid = state.codeError == EmailCodeError.INVALID,
        canConfirm = state.canConfirm,
        onCodeChanged = { viewModel.processCommand(EmailVerificationUiCommand.InputCode(it)) },
        onConfirm = { viewModel.processCommand(EmailVerificationUiCommand.Confirm) },
        onResend = { viewModel.processCommand(EmailVerificationUiCommand.Resend) },
        onBack = onBack,
        modifier = modifier
    )
}
