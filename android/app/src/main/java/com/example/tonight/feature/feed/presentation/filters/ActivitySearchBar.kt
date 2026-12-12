package com.example.tonight.feature.feed.presentation.filters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.model.Category

@Composable
internal fun ActivitySearchBar(
    searchText: String,
    filters: ActivityFilters,
    onSearchChanged: (String) -> Unit,
    onApplyFilters: (ActivityFilters) -> Unit,
    modifier: Modifier = Modifier,
    categories: List<Category> = emptyList(),
    fixedCategoryId: Long? = null,
) {
    var showFilters by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = searchText,
            onValueChange = onSearchChanged,
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.activity_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (searchText.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChanged("") }) {
                        Icon(Icons.Filled.Close, stringResource(R.string.activity_search_clear))
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        )
        FilterChip(
            selected = filters != ActivityFilters(),
            onClick = {
                focusManager.clearFocus()
                showFilters = true
            },
            label = { Text(stringResource(R.string.activity_filters_title)) },
        )
    }

    if (showFilters) {
        ActivityFiltersSheet(
            applied = filters,
            categories = categories,
            fixedCategoryId = fixedCategoryId,
            onDismiss = { showFilters = false },
            onApply = {
                onApplyFilters(it)
                showFilters = false
            },
        )
    }
}
