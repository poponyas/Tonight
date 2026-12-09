package com.example.tonight.feature.auth.presentation.registration.profile

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthBackButton
import com.example.tonight.feature.auth.presentation.components.AuthNameField
import com.example.tonight.feature.auth.presentation.components.AuthPrimaryButton
import com.example.tonight.feature.auth.presentation.registration.RegistrationStepHeader
import com.example.tonight.ui.components.CitySelectionRow

@Composable
fun RegistrationProfileScreen(
    onBack: () -> Unit,
    onSelectCity: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegistrationProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    RegistrationProfileContent(
        state = state,
        onCommand = viewModel::processCommand,
        onBack = onBack,
        onSelectCity = onSelectCity,
        onContinue = onContinue,
        modifier = modifier
    )
}

@Composable
private fun RegistrationProfileContent(
    state: RegistrationProfileUiState,
    onCommand: (RegistrationProfileCommand) -> Unit,
    onBack: () -> Unit,
    onSelectCity: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Surface(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(focusManager) {
                detectTapGestures(
                    onTap = { focusManager.clearFocus() }
                )
            },
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxSize()
            ) {
                AuthBackButton(
                    onBack = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            top = 16.dp,
                            end = 16.dp
                        )
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                ) {
                    Spacer(Modifier.height(16.dp))

                    RegistrationStepHeader(
                        title = stringResource(
                            R.string.auth_registration_profile_title
                        ),
                        description = stringResource(
                            R.string.auth_registration_profile_description
                        )
                    )

                    Spacer(Modifier.height(24.dp))

                    AuthNameField(
                        value = state.name,
                        onValueChange = {
                            onCommand(
                                RegistrationProfileCommand.InputName(it)
                            )
                        },
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        errorMessage = if (state.isNameTooLong) {
                            stringResource(
                                R.string.auth_registration_profile_name_too_long,
                                MAX_REGISTRATION_NAME_LENGTH
                            )
                        } else null
                    )

                    Spacer(Modifier.height(16.dp))

                    CitySelectionRow(
                        cityName = state.selectedCity?.name,
                        onClick = {
                            focusManager.clearFocus()
                            onSelectCity()
                        }
                    )
                }

                AuthPrimaryButton(
                    text = stringResource(
                        R.string.auth_registration_profile_continue
                    ),
                    onClick = {
                        focusManager.clearFocus()
                        onContinue()
                    },
                    enabled = state.canContinue,
                    modifier = Modifier.padding(
                        start = 24.dp,
                        end = 24.dp,
                        top = 16.dp,
                        bottom = 24.dp
                    )
                )
            }
        }
    }
}