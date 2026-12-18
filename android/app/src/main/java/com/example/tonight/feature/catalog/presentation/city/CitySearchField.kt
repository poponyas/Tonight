package com.example.tonight.feature.catalog.presentation.city

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.ui.components.FormTextField

@Composable
fun CitySearchField(
    value: String,
    onValueChange: (String) -> Unit,
    keyboardActions: KeyboardActions
) {
    FormTextField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(R.string.auth_city_selection_search_label),
        placeholder = stringResource(R.string.auth_city_selection_search_placeholder),
        icon = R.drawable.ic_auth_search,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = keyboardActions,
        trailingContent = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.auth_city_selection_clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else {
            null
        },
    )
}
