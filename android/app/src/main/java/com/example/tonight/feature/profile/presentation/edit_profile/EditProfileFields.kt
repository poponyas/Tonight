package com.example.tonight.feature.profile.presentation.edit_profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tonight.R
import com.example.tonight.feature.profile.presentation.components.ProfileAvatar

@Composable
fun EditProfileField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    error: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, style = typography.labelMedium)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(text = placeholder, style = typography.bodyMedium) },
            textStyle = typography.bodyMedium,
            isError = error != null,
            singleLine = singleLine,
            minLines = minLines,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceVariant,
                unfocusedContainerColor = colors.surfaceVariant,
                focusedBorderColor = colors.secondary,
                unfocusedBorderColor = colors.outline,
                cursorColor = colors.secondary,
            ),
        )
        if (error != null) Text(error, style = typography.bodySmall, color = colors.error)
    }
}

@Composable
fun AvatarEdit(
    displayName: String,
    onEditClick: () -> Unit,
    imageSource: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Box(modifier = modifier.size(160.dp)) {
        ProfileAvatar(
            displayName = displayName,
            imageSource = imageSource,
            initialStyle = MaterialTheme.typography.headlineSmall.copy(fontSize = 50.sp, lineHeight = 50.sp),
            modifier = Modifier.fillMaxSize(),
        )

        FilledIconButton(
            onClick = onEditClick,
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.edit_profile_avatar),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
