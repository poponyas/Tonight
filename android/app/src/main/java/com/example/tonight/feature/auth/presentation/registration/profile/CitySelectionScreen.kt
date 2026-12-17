package com.example.tonight.feature.auth.presentation.registration.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.model.City
import com.example.tonight.feature.auth.domain.result.CatalogResult
import com.example.tonight.feature.auth.presentation.components.AuthBackButton
import com.example.tonight.feature.auth.presentation.components.AuthCitySearchField
import com.example.tonight.feature.auth.presentation.components.AuthTextAction
import com.example.tonight.feature.auth.presentation.registration.RegistrationStepHeader

private const val NEXT_PAGE_KEY = "next-page"

@Composable
fun CitySelectionScreen(
    onBack: () -> Unit,
    onCitySelected: (City) -> Unit,
    modifier: Modifier = Modifier,
    selectedCityId: Long? = null,
    viewModel: CitySelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CitySelectionContent(
        state = state,
        selectedCityId = selectedCityId,
        onCommand = viewModel::processCommand,
        onBack = onBack,
        onCitySelected = onCitySelected,
        modifier = modifier,
    )
}

@Composable
private fun CitySelectionContent(
    state: CitySelectionUiState,
    selectedCityId: Long?,
    onCommand: (CitySelectionCommand) -> Unit,
    onBack: () -> Unit,
    onCitySelected: (City) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier
                .fillMaxSize()) {
                AuthBackButton(
                    onBack = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
                Column(modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 440.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(16.dp))
                    RegistrationStepHeader(
                        title = stringResource(R.string.auth_city_selection_title),
                        description = stringResource(R.string.auth_city_selection_description),
                    )
                    Spacer(Modifier.height(24.dp))
                    AuthCitySearchField(
                        value = state.query,
                        onValueChange = { onCommand(CitySelectionCommand.QueryChanged(it)) },
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    )
                    Spacer(Modifier.height(16.dp))

                    val resultArea = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                    when (val results = state.results) {
                        CitySearchResults.Loading -> {
                            Box(resultArea, contentAlignment = Alignment.Center) {
                                CityLoading(label = R.string.auth_city_selection_loading)
                            }
                        }

                        is CitySearchResults.Failed -> {
                            CenteredCityStatus(resultArea) {
                                CityLoadError(
                                    description = results.error.messageRes(),
                                    onRetry = { onCommand(CitySelectionCommand.RetrySearch) },
                                )
                            }
                        }

                        is CitySearchResults.Loaded -> {
                            if (results.cities.isEmpty()) {
                                CenteredCityStatus(resultArea) {
                                    Text(
                                        text = stringResource(R.string.auth_city_selection_no_results),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            } else {
                                key(state.query.trim()) {
                                    CityResultsList(
                                        results = results,
                                        selectedCityId = selectedCityId,
                                        onCitySelected = { city ->
                                            focusManager.clearFocus()
                                            onCitySelected(city)
                                        },
                                        onLoadMore = { onCommand(CitySelectionCommand.LoadNextPage) },
                                        modifier = resultArea,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CityResultsList(
    results: CitySearchResults.Loaded,
    selectedCityId: Long?,
    onCitySelected: (City) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(results.nextPage) {
        if (results.nextPage is CityNextPage.Failed &&
            !listState.isScrollInProgress &&
            listState.layoutInfo.visibleItemsInfo.any { it.key == NEXT_PAGE_KEY }
        ) {
            listState.animateScrollToItem(results.cities.size)
        }
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(
            results.cities,
            key = { it.id }
        ) { city ->
            CitySearchResultRow(
                city = city,
                isSelected = city.id == selectedCityId,
                onClick = { onCitySelected(city) },
            )
        }

        if (results.nextPage != CityNextPage.End) {
            item(key = NEXT_PAGE_KEY) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (val nextPage = results.nextPage) {
                        CityNextPage.Available -> OutlinedButton(onClick = onLoadMore) {
                            Text(
                                text = stringResource(R.string.auth_city_selection_load_more),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }

                        CityNextPage.Loading -> CityLoading(label = R.string.auth_city_selection_loading_more)
                        is CityNextPage.Failed -> CityLoadError(
                            description = nextPage.error.messageRes(),
                            onRetry = onLoadMore,
                        )

                        CityNextPage.End -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredCityStatus(
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

@Composable
private fun CityLoadError(
    modifier: Modifier = Modifier,
    @StringRes description: Int,
    onRetry: () -> Unit,
) {
    Column(
        modifier = modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(
            modifier = Modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.auth_city_selection_load_error),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        AuthTextAction(
            text = stringResource(R.string.auth_city_selection_retry),
            onClick = onRetry,
        )
    }
}

@Composable
private fun CityLoading(
    modifier: Modifier = Modifier,
    @StringRes label: Int
) {
    Column(
        modifier = modifier.padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        Text(
            text = stringResource(label),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun CitySearchResultRow(
    city: City,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = city.name, style = MaterialTheme.typography.labelLarge)
                Text(
                    text = city.regionName,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                imageVector = if (isSelected) Icons.Filled.Check else Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = if (isSelected) colors.secondary else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        HorizontalDivider(color = colors.outline)
    }
}

@StringRes
private fun CatalogResult.Error.messageRes() = when (this) {
    CatalogResult.Error.InvalidRequest -> R.string.auth_city_selection_error_request
    CatalogResult.Error.Connection -> R.string.auth_city_selection_error_connection
    CatalogResult.Error.Server -> R.string.auth_city_selection_error_server
    CatalogResult.Error.InvalidResponse -> R.string.auth_city_selection_error_response
}
