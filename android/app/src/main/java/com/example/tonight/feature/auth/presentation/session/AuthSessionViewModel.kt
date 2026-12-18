package com.example.tonight.feature.auth.presentation.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.result.SessionResult
import com.example.tonight.feature.auth.domain.result.SessionResult.Error
import com.example.tonight.feature.auth.domain.session.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class AuthSessionViewModel @Inject constructor(
    private val manageSession: SessionManager
) : ViewModel() {
    val account = manageSession.account

    private val _uiState = MutableStateFlow(AuthSessionUiState())
    val uiState = _uiState.asStateFlow()
    private var operation: Job? = null

    init {
        restore()
    }

    fun processCommand(command: AuthSessionCommand) {
        when (command) {
            AuthSessionCommand.Restore -> restore()
            AuthSessionCommand.ClearLocalSession -> clearLocalSession()
            AuthSessionCommand.Logout -> logout()
            AuthSessionCommand.FinishOnboarding -> finishOnboarding()
        }
    }

    private fun restore() {
        if (operation?.isActive == true) return
        _uiState.value = AuthSessionUiState()
        operation = viewModelScope.launch {
            val result = manageSession.restore()
            val error = result as? Error

            _uiState.value = AuthSessionUiState(
                isRestoring = false,
                restoreError = error
            )
        }
    }

    suspend fun hasAdminAccess(userId: UUID): Boolean = manageSession.hasAdminAccess(userId)

    private fun clearLocalSession() {
        if (operation?.isActive == true) return
        operation = viewModelScope.launch {
            val result = manageSession.clearLocalSession()
            _uiState.value = AuthSessionUiState(isRestoring = false, restoreError = result as? Error)
        }
    }

    private fun logout() = runSessionAction {
        manageSession.logout()
    }

    private fun finishOnboarding() = runSessionAction {
        manageSession.finishOnboarding()
    }

    private fun runSessionAction(
        action: suspend () -> SessionResult<Unit>
    ) {
        if (operation?.isActive == true) return

        _uiState.update {
            it.copy(isWorking = true, actionError = null)
        }

        operation = viewModelScope.launch {
            val error = action() as? Error

            _uiState.update {
                it.copy(isWorking = false, actionError = error)
            }
        }
    }
}

data class AuthSessionUiState(
    val isRestoring: Boolean = true,
    val restoreError: Error? = null,
    val isWorking: Boolean = false,
    val actionError: Error? = null,
)

fun SessionResult.Error.messageRes(): Int = when (this) {
    Error.InvalidCredentials -> R.string.auth_login_invalid_credentials
    Error.InvalidEmail -> R.string.auth_email_invalid
    Error.Unauthorized -> R.string.auth_session_unauthorized
    Error.Connection -> R.string.auth_registration_connection_error
    Error.Storage -> R.string.auth_session_storage_error
    Error.InvalidRequest, Error.InvalidResponse, Error.Server -> R.string.auth_session_request_error
}

sealed interface AuthSessionCommand {
    data object Restore : AuthSessionCommand
    data object ClearLocalSession : AuthSessionCommand
    data object Logout : AuthSessionCommand
    data object FinishOnboarding : AuthSessionCommand
}
