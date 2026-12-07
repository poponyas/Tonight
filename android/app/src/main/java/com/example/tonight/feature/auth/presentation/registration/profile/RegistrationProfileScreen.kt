package com.example.tonight.feature.auth.presentation.registration.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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

@OptIn(ExperimentalLayoutApi::class)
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
    val isKeyboardVisible = WindowInsets.isImeVisible ||
        WindowInsets.ime.getBottom(LocalDensity.current) > 0

    Surface(
        modifier = modifier.fillMaxSize().pointerInput(focusManager) {
            detectTapGestures(onTap = { focusManager.clearFocus() })
        },
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .widthIn(max = 440.dp)
                    .fillMaxSize()
            ) {
                AuthBackButton(
                    onBack = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .safeDrawingPadding()
                        .padding(horizontal = 24.dp)
                ) {
                    Spacer(Modifier.height(16.dp))
                    RegistrationStepHeader(
                        title = stringResource(R.string.auth_registration_profile_title),
                        description = stringResource(R.string.auth_registration_profile_description)
                    )
                    Spacer(Modifier.height(24.dp))
                    AuthNameField(
                        value = state.name,
                        onValueChange = { onCommand(RegistrationProfileCommand.InputName(it)) },
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        errorMessage = if (state.isNameTooLong) {
                            stringResource(R.string.auth_registration_profile_name_too_long, MAX_REGISTRATION_NAME_LENGTH)
                        } else null,
                    )
                    Spacer(Modifier.height(16.dp))
                    CitySelectionRow(
                        cityName = state.selectedCity?.name,
                        onClick = {
                            focusManager.clearFocus()
                            onSelectCity()
                        }
                    )

                    if (!isKeyboardVisible) {
                        Spacer(Modifier.weight(1f))
                        AuthPrimaryButton(
                            text = stringResource(R.string.auth_registration_profile_continue),
                            onClick = {
                                if (state.canContinue) {
                                    focusManager.clearFocus()
                                    onContinue()
                                }
                            },
                            enabled = state.canContinue,
                            modifier = Modifier.padding(top = 16.dp, bottom = 24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CitySelectionRow(cityName: String?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.auth_registration_profile_city_label)
    Text(text = label, style = MaterialTheme.typography.labelMedium)
    Spacer(Modifier.height(6.dp))
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = cityName ?: stringResource(R.string.auth_registration_profile_city_placeholder),
                style = MaterialTheme.typography.bodyMedium,
                color = if (cityName == null) colors.onSurfaceVariant else colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
