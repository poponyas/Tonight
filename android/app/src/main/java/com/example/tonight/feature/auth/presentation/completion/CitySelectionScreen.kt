package com.example.tonight.feature.auth.presentation.completion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthBackButton
import com.example.tonight.feature.auth.presentation.components.AuthCitySearchField

@Composable
fun CitySelectionScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CitySelectionViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    BackHandler(onBack = onBack)

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
                        title = stringResource(R.string.auth_city_selection_title),
                        description = stringResource(R.string.auth_city_selection_description)
                    )
                    Spacer(Modifier.height(24.dp))
                    AuthCitySearchField(
                        value = state.query,
                        onValueChange = viewModel::updateQuery,
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
                    )
                    Spacer(Modifier.height(16.dp))

                    if (state.results.isEmpty()) {
                        Text(
                            text = stringResource(R.string.auth_city_selection_no_results),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(state.results, key = { it.id }) { city ->
                                CitySearchResultRow(
                                    city = city,
                                    selected = city.id == state.selectedCityId,
                                    onClick = {
                                        focusManager.clearFocus()
                                        viewModel.selectCity(city.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CitySearchResultRow(city: CitySearchResult, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = city.name, style = MaterialTheme.typography.labelLarge)
            Text(
                text = city.regionName,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Icon(
            imageVector = if (selected) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
    }
    HorizontalDivider(color = colors.outline)
}
