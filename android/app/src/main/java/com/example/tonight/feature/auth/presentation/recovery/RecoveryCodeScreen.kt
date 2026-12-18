package com.example.tonight.feature.auth.presentation.recovery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.repository.ResetResult
import com.example.tonight.feature.auth.presentation.components.AuthCodeContent
import com.example.tonight.feature.auth.presentation.components.AuthPasswordField

@Composable
fun RecoveryCodeScreen(
    email: String,
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    viewModel: PasswordRecoveryViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val back = {
        if (!viewModel.uiState.value.isBusy) {
            viewModel.processCommand(PasswordRecoveryCommand.LeaveResetForm)
            onBack()
        }
    }

    BackHandler(onBack = back)
    LaunchedEffect(viewModel, email) {
        viewModel.processCommand(PasswordRecoveryCommand.ShowResetForm(email))
        viewModel.passwordSaved.collect { onSuccess() }
    }

    val save = {
        focusManager.clearFocus()
        viewModel.processCommand(PasswordRecoveryCommand.SavePassword(email))
    }
    val codeError = when (state.codeError) {
        RecoveryFieldError.Required -> stringResource(R.string.auth_recovery_code_required)
        RecoveryFieldError.Invalid -> stringResource(R.string.auth_recovery_code_rejected)
        else -> null
    }

    AuthCodeContent(
        title = stringResource(R.string.auth_recovery_reset_title),
        description = stringResource(R.string.auth_recovery_code_description, email),
        code = state.code,
        resendSeconds = state.resendSeconds,
        errorMessage = codeError,
        isCodeInvalid = codeError != null,
        revealCodeError = true,
        canConfirm = !state.isBusy,
        onCodeChanged = { viewModel.processCommand(PasswordRecoveryCommand.OnCodeChanged(it)) },
        onConfirm = save,
        onResend = { viewModel.processCommand(PasswordRecoveryCommand.ResendCode(email)) },
        onBack = back,
        codeLength = RECOVERY_CODE_LENGTH,
        canResend = !state.isBusy,
        confirmLabel = stringResource(R.string.auth_new_password_save),
        progressMessage = when {
            state.isSending -> stringResource(R.string.auth_registration_sending)
            state.isSaving -> stringResource(R.string.auth_recovery_saving)
            else -> null
        },
        beforeConfirm = {
            if (state.codeRequestedAgain) {
                Text(
                    text = stringResource(R.string.auth_recovery_requested_again),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
            }
            AuthPasswordField(
                value = state.password,
                onValueChange = { viewModel.processCommand(PasswordRecoveryCommand.OnPasswordChanged(it)) },
                label = stringResource(R.string.auth_new_password_title),
                errorMessage = passwordErrorText(state.passwordError),
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(14.dp))
            AuthPasswordField(
                value = state.confirmation,
                onValueChange = { viewModel.processCommand(PasswordRecoveryCommand.OnConfirmationChanged(it)) },
                label = stringResource(R.string.auth_new_password_confirm_label),
                errorMessage = passwordErrorText(state.confirmationError),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
            RecoveryRequestError(state.requestError)
            Spacer(Modifier.height(18.dp))
        },
    )
}

@Composable
private fun passwordErrorText(error: RecoveryFieldError?): String? = when (error) {
    RecoveryFieldError.Required -> stringResource(R.string.empty_input)
    RecoveryFieldError.TooShort -> stringResource(R.string.auth_password_min_length, MIN_NEW_PASSWORD_LENGTH)
    RecoveryFieldError.Mismatch -> stringResource(R.string.auth_password_mismatch)
    RecoveryFieldError.Invalid -> stringResource(R.string.auth_recovery_password_invalid)
    null -> null
}

@Composable
fun RecoveryRequestError(error: ResetResult?, sendingCode: Boolean = false) {
    val message = when (error) {
        ResetResult.Error.Connection -> R.string.auth_registration_connection_error
        ResetResult.Error.Server -> if (sendingCode) R.string.auth_registration_send_error else R.string.auth_recovery_server_error
        ResetResult.Error.InvalidEmail -> if (sendingCode) null else R.string.auth_recovery_email_invalid
        ResetResult.Error.InvalidRequest, ResetResult.Error.InvalidCode, ResetResult.Error.InvalidPassword -> R.string.auth_code_request_error
        ResetResult.Success, null -> null
    }
    if (message != null) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(message),
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}
