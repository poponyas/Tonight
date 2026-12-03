package com.example.tonight.feature.auth.presentation.registration.verification

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.result.RegistrationCodeResult.Error
import com.example.tonight.feature.auth.presentation.components.AuthCodeContent
import com.example.tonight.feature.auth.presentation.components.AuthTextAction
import com.example.tonight.feature.auth.domain.model.RegistrationAttempt

@Composable
fun EmailVerificationScreen(
    attempt: RegistrationAttempt,
    onVerified: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EmailVerificationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val verified by rememberUpdatedState(onVerified)
    LaunchedEffect(viewModel, attempt) { viewModel.initialize(attempt) }
    LaunchedEffect(viewModel) { viewModel.verified.collect { verified() } }

    val errorMessage = when (state.attemptError ?: state.requestError ?: state.codeError) {
        Error.InvalidCode -> R.string.auth_code_invalid
        Error.CodeExpired -> R.string.auth_code_expired
        Error.AttemptsExceeded -> R.string.auth_code_attempts_exceeded
        Error.AttemptExpired -> R.string.auth_code_attempt_expired
        Error.AttemptNotFound -> R.string.auth_code_attempt_not_found
        Error.AlreadyCompleted -> R.string.auth_code_attempt_completed
        Error.TooSoon -> R.string.auth_registration_send_too_soon
        Error.Connection -> R.string.auth_registration_connection_error
        Error.InvalidRequest, Error.InvalidResponse, Error.Server, Error.AlreadyVerified -> R.string.auth_code_request_error
        null -> null
    }
    val progressMessage = when (state.request) {
        EmailVerificationRequest.Confirm -> stringResource(R.string.auth_code_checking)
        EmailVerificationRequest.Resend -> stringResource(R.string.auth_registration_sending)
        null -> null
    }

    AuthCodeContent(
        title = stringResource(R.string.auth_verify_email_title),
        description = stringResource(R.string.auth_verify_email_description, attempt.email),
        code = state.code,
        codeLength = REGISTRATION_CODE_LENGTH,
        resendSeconds = if (state.restartRequired) 0 else state.resendSeconds,
        errorMessage = errorMessage?.let { stringResource(it) },
        isCodeInvalid = state.codeError == Error.InvalidCode,
        canConfirm = state.canConfirm,
        onCodeChanged = { viewModel.processCommand(EmailVerificationUiCommand.InputCode(it)) },
        onConfirm = { viewModel.processCommand(EmailVerificationUiCommand.Confirm) },
        onResend = { viewModel.processCommand(EmailVerificationUiCommand.Resend) },
        onBack = onBack,
        modifier = modifier,
        footer = if (state.restartRequired) {
            { AuthTextAction(text = stringResource(R.string.auth_code_restart), onClick = onBack) }
        } else null,
        showResend = !state.restartRequired,
        canResend = state.canResend,
        progressMessage = progressMessage,
    )
}
