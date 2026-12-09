package com.example.tonight.feature.auth.presentation.registration.verification

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.model.RegistrationAttempt
import com.example.tonight.feature.auth.domain.result.RegistrationCodeResult.Error
import com.example.tonight.feature.auth.presentation.components.AuthCodeContent
import com.example.tonight.feature.auth.presentation.components.AuthTextAction

@Composable
fun EmailVerificationScreen(
    attempt: RegistrationAttempt,
    onVerified: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EmailVerificationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, attempt) {
        viewModel.initialize(attempt)
    }

    LaunchedEffect(viewModel) {
        viewModel.verified.collect {
            onVerified()
        }
    }

    AuthCodeContent(
        title = stringResource(R.string.auth_verify_email_title),
        description = stringResource(R.string.auth_verify_email_description, attempt.email),
        code = state.code,
        codeLength = REGISTRATION_CODE_LENGTH,
        resendSeconds = if (state.restartRequired) 0 else state.resendSeconds,
        errorMessage = errorText(state),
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
        progressMessage = progressText(state.request),
    )
}

@Composable
private fun errorText(state: EmailVerificationUiState): String? {
    return when (state.attemptError ?: state.requestError ?: state.codeError) {
        Error.InvalidCode -> stringResource(R.string.auth_code_invalid)
        Error.CodeExpired -> stringResource(R.string.auth_code_expired)
        Error.AttemptsExceeded -> stringResource(R.string.auth_code_attempts_exceeded)
        Error.AttemptExpired -> stringResource(R.string.auth_code_attempt_expired)
        Error.AttemptNotFound -> stringResource(R.string.auth_code_attempt_not_found)
        Error.AlreadyCompleted -> stringResource(R.string.auth_code_attempt_completed)
        Error.TooSoon -> stringResource(R.string.auth_registration_send_too_soon)
        Error.Connection -> stringResource(R.string.auth_registration_connection_error)
        Error.InvalidRequest,
        Error.InvalidResponse,
        Error.Server,
        Error.AlreadyVerified -> stringResource(R.string.auth_code_request_error)

        null -> null
    }
}

@Composable
private fun progressText(request: EmailVerificationRequest?): String? {
    return when (request) {
        EmailVerificationRequest.Confirm ->
            stringResource(R.string.auth_code_checking)

        EmailVerificationRequest.Resend ->
            stringResource(R.string.auth_registration_sending)

        null -> null
    }
}