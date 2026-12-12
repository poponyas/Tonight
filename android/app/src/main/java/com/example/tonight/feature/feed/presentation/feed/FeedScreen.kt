package com.example.tonight.feature.feed.presentation.feed

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.model.Category
import com.example.tonight.feature.feed.presentation.filters.ActivityFilters
import com.example.tonight.feature.feed.presentation.filters.ActivitySearchBar

@Composable
internal fun FeedScreen(
    uiState: FeedUiState,
    onRetry: () -> Unit,
    onRetrySection: (Long) -> Unit,
    onSelectCity: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onApplyFilters: (ActivityFilters) -> Unit,
    onOpenCategory: (Category) -> Unit,
    onActivityClick: (Long) -> Unit,
    isLoggingOut: Boolean,
    errorMessage: String?,
    onLogout: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Text(
                text = stringResource(R.string.feed_title),
                modifier = Modifier.padding(start = 16.dp, top = 16.dp),
                style = MaterialTheme.typography.headlineSmall,
            )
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
                loaded == null || loaded.activities.isNotEmpty()
            }
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    uiState.isLoading -> CircularProgressIndicator()
                    uiState.hasCatalogError -> FeedLoadError(onRetry)
                    visibleSections.isEmpty() -> Text(
                        text = stringResource(
                            if (uiState.searchText.isNotBlank() || uiState.filters.narrowsResults) {
                                R.string.category_no_matches
                            } else R.string.feed_empty,
                        ),
                        modifier = Modifier.padding(horizontal = 24.dp),
                        textAlign = TextAlign.Center,
                    )
                    else -> key(uiState.query) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            items(visibleSections, key = { it.category.id }) { section ->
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

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                errorMessage?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                TextButton(onClick = onLogout, enabled = !isLoggingOut) {
                    val label = if (isLoggingOut) R.string.auth_logout_wait else R.string.auth_logout_action
                    Text(stringResource(label))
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
            is FeedSectionContent.Loaded -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(content.activities, key = { it.id }) { activity ->
                    ActivityCard(
                        activity = activity,
                        onClick = { onActivityClick(activity.id) },
                        modifier = Modifier.width(220.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedLoadError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(stringResource(R.string.feed_load_error))
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.feed_retry))
        }
    }
}
