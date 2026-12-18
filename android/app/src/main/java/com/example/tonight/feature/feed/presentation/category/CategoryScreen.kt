package com.example.tonight.feature.feed.presentation.category

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.presentation.ActivityListEmpty
import com.example.tonight.feature.feed.presentation.components.SearchProgress
import com.example.tonight.feature.feed.presentation.feed.ActivityCard
import com.example.tonight.feature.feed.presentation.filters.ActivityFilters
import com.example.tonight.feature.feed.presentation.filters.ActivitySearchBar
import com.example.tonight.ui.components.BackButtonRow
import com.example.tonight.ui.components.ScreenTitle
import kotlinx.coroutines.flow.first

private const val LOAD_MORE_THRESHOLD = 4

@Composable
fun CategoryScreen(
    state: CategoryUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onApplyFilters: (ActivityFilters) -> Unit,
    onResetSearchAndFilters: () -> Unit,
    onActivityClick: (Long) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val gridState = key(state.query) { rememberLazyGridState() }
    val nextOffset = state.nextOffset.takeIf {
        state.items.isNotEmpty() && !state.isLoading && !state.hasError
    }
    LaunchedEffect(gridState, nextOffset) {
        if (nextOffset != null) {
            val threshold = state.items.size - LOAD_MORE_THRESHOLD
            snapshotFlow {
                gridState.layoutInfo.visibleItemsInfo.any { it.index >= threshold }
            }.first { it }
            onLoadMore()
        }
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            BackButtonRow(onBack = onBack, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                ScreenTitle(state.categoryName)
                Text(state.cityName, style = MaterialTheme.typography.bodyMedium)
            }

            ActivitySearchBar(
                searchText = state.searchText,
                filters = state.filters,
                onSearchChanged = onSearchChanged,
                onApplyFilters = onApplyFilters,
                fixedCategoryId = state.categoryId,
            )

            if (state.changingSearch && state.isLoading) SearchProgress()
            if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        state.isLoading -> CircularProgressIndicator()
                        state.hasError -> ActivityListEmpty(
                            Icons.Outlined.Refresh,
                            stringResource(if (state.isRefreshing) R.string.feed_refresh_error else R.string.feed_load_error),
                        ) {
                            TextButton(onClick = onRetry) { Text(stringResource(R.string.feed_retry)) }
                        }
                        else -> {
                            val filtered = state.searchText.isNotBlank() || state.filters.narrowsResults
                            ActivityListEmpty(
                                icon = if (filtered) Icons.Outlined.Search else Icons.Outlined.CalendarToday,
                                message = stringResource(if (filtered) R.string.category_no_matches else R.string.category_empty),
                            ) {
                                if (filtered) {
                                    TextButton(onClick = {
                                        focusManager.clearFocus()
                                        onResetSearchAndFilters()
                                    }) { Text(stringResource(R.string.category_reset_filters)) }
                                }
                            }
                        }
                    }
                }
            } else {
                if (state.isRefreshing && state.hasError) {
                    CategoryLoadError(R.string.feed_refresh_error, onRetry, Modifier.fillMaxWidth().padding(8.dp))
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.items, key = { it.id }) { activity ->
                        ActivityCard(
                            activity = activity,
                            onClick = { onActivityClick(activity.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (!state.isRefreshing && (state.isLoading || state.hasError)) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.isLoading) {
                                    CircularProgressIndicator()
                                } else {
                                    CategoryLoadError(R.string.category_load_more_error, onRetry)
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
private fun CategoryLoadError(
    @StringRes message: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = stringResource(message), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.feed_retry))
        }
    }
}
