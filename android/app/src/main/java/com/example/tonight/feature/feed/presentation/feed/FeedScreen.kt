package com.example.tonight.feature.feed.presentation.feed

import com.example.tonight.ui.components.ScreenTitle
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.model.Category
import com.example.tonight.feature.feed.presentation.ActivityListEmpty
import com.example.tonight.feature.feed.presentation.filters.ActivityFilters
import com.example.tonight.feature.feed.presentation.filters.ActivitySearchBar

@Composable
internal fun FeedScreen(
    uiState: FeedUiState,
    onRetry: () -> Unit,
    onRetrySection: (Long) -> Unit,
    onRetryRecommendations: () -> Unit,
    onSelectCity: () -> Unit,
    onCreateActivity: () -> Unit,
    onOpenAdminStatistics: (() -> Unit)?,
    onSearchChanged: (String) -> Unit,
    onApplyFilters: (ActivityFilters) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onActivityClick: (Long) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreenTitle(
                    text = stringResource(R.string.feed_screen_title),
                    modifier = Modifier.weight(1f),
                )
                if (onOpenAdminStatistics != null) {
                    IconButton(onClick = onOpenAdminStatistics, modifier = Modifier.padding(end = 8.dp)) {
                        Icon(Icons.Outlined.BarChart, stringResource(R.string.statistics_admin_title))
                    }
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                    IconButton(onClick = onCreateActivity) {
                        Icon(Icons.Default.Add, stringResource(R.string.activity_create))
                    }
                }
            }
            uiState.city?.let { city ->
                TextButton(
                    onClick = onSelectCity,
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Text(stringResource(R.string.feed_city_action, city.name))
                }
            }

            if (uiState.city != null) {
                ActivitySearchBar(
                    searchText = uiState.searchText,
                    filters = uiState.filters,
                    onSearchChanged = onSearchChanged,
                    onApplyFilters = onApplyFilters,
                    categories = uiState.filterCategories,
                )
            }

            val visibleSections = uiState.sections.filter { section ->
                val loaded = section.content as? FeedSectionContent.Loaded
                loaded == null || loaded.activities.isNotEmpty() || loaded.refreshFailed
            }
            key(uiState.query) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (uiState.searchText.isBlank()) {
                        item { RecommendationSection(uiState.recommendations, onRetryRecommendations, onActivityClick) }
                    }
                    when {
                        uiState.isLoading -> item {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        }
                        uiState.hasLoadError -> item {
                            ActivityListEmpty(Icons.Outlined.Refresh, stringResource(R.string.feed_load_error)) {
                                TextButton(onClick = onRetry) { Text(stringResource(R.string.feed_retry)) }
                            }
                        }
                        visibleSections.isEmpty() -> item {
                            when {
                                uiState.searchText.isNotBlank() -> ActivityListEmpty(
                                    Icons.Outlined.Search, stringResource(R.string.feed_search_empty, uiState.searchText.trim()),
                                ) {
                                    TextButton(onClick = { focusManager.clearFocus(); onSearchChanged("") }) {
                                        Text(stringResource(R.string.activity_search_clear))
                                    }
                                }
                                uiState.filters.narrowsResults -> ActivityListEmpty(
                                    Icons.Outlined.Tune, stringResource(R.string.feed_filters_empty),
                                ) {
                                    TextButton(onClick = { onApplyFilters(ActivityFilters()) }) {
                                        Text(stringResource(R.string.category_reset_filters))
                                    }
                                }
                                else -> ActivityListEmpty(Icons.Outlined.CalendarToday, stringResource(R.string.feed_empty)) {
                                    TextButton(onClick = onSelectCity) { Text(stringResource(R.string.feed_choose_another_city)) }
                                }
                            }
                        }
                        else -> items(visibleSections, key = { it.category.id }) { section ->
                            FeedCategorySection(
                                section = section,
                                onRetry = { onRetrySection(section.category.id) },
                                onActivityClick = onActivityClick,
                                onOpenCategory = { onOpenCategory(section.category) },
                            )
                        }
                    }
                }
            }

        }
    }
}

@Composable
private fun FeedCategorySection(
    section: FeedSection,
    onRetry: () -> Unit,
    onActivityClick: (Long) -> Unit,
    onOpenCategory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = section.category.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            if (section.content is FeedSectionContent.Loaded) {
                TextButton(onClick = onOpenCategory) {
                    Text(stringResource(R.string.feed_category_all))
                }
            }
        }
        when (val content = section.content) {
            FeedSectionContent.Loading -> CircularProgressIndicator(
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            FeedSectionContent.Error -> FeedLoadError(
                onRetry = onRetry,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            is FeedSectionContent.Loaded -> {
                if (content.refreshFailed) {
                    FeedLoadError(onRetry, Modifier.padding(horizontal = 16.dp), R.string.feed_refresh_error)
                }
                if (content.activities.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(content.activities, key = { it.id }) { activity ->
                            ActivityCard(
                                activity = activity,
                                onClick = { onActivityClick(activity.id) },
                                modifier = Modifier.width(150.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedLoadError(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes message: Int = R.string.feed_load_error,
) {
    Column(modifier = modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(message), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.feed_retry))
        }
    }
}

@Composable
private fun RecommendationSection(
    content: FeedSectionContent,
    onRetry: () -> Unit,
    onActivityClick: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
        Text(stringResource(R.string.feed_recommendations), modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
        when (content) {
            FeedSectionContent.Loading -> CircularProgressIndicator(modifier = Modifier.padding(horizontal = 16.dp))
            FeedSectionContent.Error -> FeedLoadError(onRetry, Modifier.padding(horizontal = 16.dp), R.string.feed_recommendations_error)
            is FeedSectionContent.Loaded -> if (content.activities.isEmpty()) {
                Text(stringResource(R.string.feed_recommendations_empty), modifier = Modifier.padding(horizontal = 16.dp))
            } else {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(content.activities, key = { it.id }) { activity ->
                        ActivityCard(
                            activity = activity,
                            onClick = { onActivityClick(activity.id) },
                            modifier = Modifier.width(216.dp).aspectRatio(1f),
                            containerColor = Color(0xFFFFEFE5),
                        )
                    }
                }
            }
        }
    }
}
