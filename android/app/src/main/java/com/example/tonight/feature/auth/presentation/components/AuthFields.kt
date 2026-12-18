package com.example.tonight.feature.auth.presentation.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.ui.components.FormTextField

@Composable
fun AuthEmailField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    FormTextField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(R.string.auth_email_label),
        placeholder = stringResource(R.string.auth_email_placeholder),
        icon = R.drawable.ic_auth_email,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = imeAction),
        keyboardActions = keyboardActions,
        modifier = modifier,
        errorMessage = errorMessage
    )
}

@Composable
fun AuthNameField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    errorMessage: String? = null,
) {
    FormTextField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(R.string.auth_registration_profile_name_label),
        placeholder = stringResource(R.string.auth_registration_profile_name_placeholder),
        icon = R.drawable.ic_auth_person,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = keyboardActions,
        modifier = modifier,
        errorMessage = errorMessage,
    )
}

@Composable
fun AuthPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    label: String = stringResource(R.string.auth_password_label),
    placeholder: String = stringResource(R.string.auth_password_placeholder)
) {
    var passwordVisible by remember { mutableStateOf(false) }

    FormTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        icon = R.drawable.ic_auth_lock,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = keyboardActions,
        modifier = modifier,
        errorMessage = errorMessage,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingContent = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                val icon =
                    if (passwordVisible) R.drawable.ic_auth_eye_off else R.drawable.ic_auth_eye
                val description =
                    if (passwordVisible) R.string.auth_password_hide else R.string.auth_password_show
                Icon(
                    painter = painterResource(icon),
                    contentDescription = stringResource(description),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
