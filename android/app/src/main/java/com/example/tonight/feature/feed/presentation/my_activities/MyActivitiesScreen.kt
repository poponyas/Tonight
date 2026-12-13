package com.example.tonight.feature.feed.presentation.my_activities

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.model.MyActivitiesScope
import com.example.tonight.feature.feed.domain.model.MyActivity
import com.example.tonight.feature.feed.presentation.feed.ActivityPlaces
import com.example.tonight.feature.feed.presentation.feed.activityStartLabel
import com.example.tonight.ui.components.CategoryIllustration
import kotlinx.coroutines.flow.first

private const val LOAD_MORE_THRESHOLD = 4

@Composable
internal fun MyActivitiesScreen(
    state: MyActivitiesUiState,
    onScopeSelected: (MyActivitiesScope) -> Unit,
    onActivityClick: (Long) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenFeed: () -> Unit,
    onCreateActivity: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.my_activities_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                )
                IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        Icon(Icons.Filled.Refresh, stringResource(R.string.my_activities_refresh))
                    }
                }
                IconButton(onClick = onCreateActivity) {
                    Icon(Icons.Filled.Add, stringResource(R.string.activity_create))
                }
            }
            MyActivitiesSections(state.scope, onScopeSelected)

            if (state.error == MyActivitiesLoadError.Refresh && state.items.isNotEmpty()) {
                MyActivitiesErrorMessage(R.string.my_activities_refresh_error, onRetry)
            }
            key(state.scope) {
                MyActivitiesContent(
                    state = state,
                    onActivityClick = onActivityClick,
                    onLoadMore = onLoadMore,
                    onRetry = onRetry,
                    onOpenFeed = onOpenFeed,
                    onCreateActivity = onCreateActivity,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MyActivitiesSections(
    activeScope: MyActivitiesScope,
    onScopeSelected: (MyActivitiesScope) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MyActivitiesScope.entries.forEach { scope ->
            val label = when (scope) {
                MyActivitiesScope.Confirmed -> R.string.my_activities_confirmed
                MyActivitiesScope.Organized -> R.string.my_activities_organized
                MyActivitiesScope.Waitlisted -> R.string.my_activities_waitlisted
                MyActivitiesScope.History -> R.string.my_activities_history
            }
            val selected = scope == activeScope
            Surface(
                modifier = Modifier.clip(shape).selectable(
                    selected = selected,
                    onClick = { onScopeSelected(scope) },
                    role = Role.Tab,
                ),
                shape = shape,
                color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surface,
                border = BorderStroke(1.dp, if (selected) colors.primary.copy(alpha = 0.24f) else colors.outlineVariant),
            ) {
                Box(
                    modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MyActivitiesContent(
    state: MyActivitiesUiState,
    onActivityClick: (Long) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenFeed: () -> Unit,
    onCreateActivity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val nextOffset = state.nextOffset.takeIf {
        state.items.isNotEmpty() && !state.isLoading && state.error == null
    }
    LaunchedEffect(listState, nextOffset) {
        if (nextOffset != null) {
            val threshold = state.items.size - LOAD_MORE_THRESHOLD
            snapshotFlow {
                listState.layoutInfo.visibleItemsInfo.any { it.index >= threshold }
            }.first { it }
            onLoadMore()
        }
    }

    if (state.items.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.isLoading -> CircularProgressIndicator()
                state.error == MyActivitiesLoadError.Refresh ->
                    MyActivitiesErrorMessage(R.string.my_activities_refresh_error, onRetry)
                state.error != null -> MyActivitiesErrorMessage(R.string.my_activities_load_error, onRetry)
                else -> EmptyMyActivities(state.scope, onOpenFeed, onCreateActivity)
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.items, key = { it.activity.id }) { item ->
                MyActivityCard(
                    item = item,
                    scope = state.scope,
                    onClick = { onActivityClick(item.activity.id) },
                )
            }
            if ((state.isLoading && !state.isRefreshing) || state.error == MyActivitiesLoadError.More) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            MyActivitiesErrorMessage(R.string.category_load_more_error, onRetry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyActivityCard(item: MyActivity, scope: MyActivitiesScope, onClick: () -> Unit) {
    val activity = item.activity
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIllustration(categoryName = activity.categoryName, modifier = Modifier.size(64.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activityStartLabel(activity.startsAt),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                when (scope) {
                    MyActivitiesScope.Organized -> ActivityPlaces(activity.availablePlaces, activity.capacity)
                    MyActivitiesScope.History -> when (item.isCancelled) {
                        true -> Text(
                            text = stringResource(R.string.my_activities_cancelled),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        null -> Text(
                            text = stringResource(R.string.my_activities_status_unavailable),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        false -> Unit
                    }
                    else -> Unit
                }
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun EmptyMyActivities(
    scope: MyActivitiesScope,
    onOpenFeed: () -> Unit,
    onCreateActivity: () -> Unit,
) {
    val message = when (scope) {
        MyActivitiesScope.Confirmed -> R.string.my_activities_confirmed_empty
        MyActivitiesScope.Organized -> R.string.my_activities_organized_empty
        MyActivitiesScope.Waitlisted -> R.string.my_activities_waitlisted_empty
        MyActivitiesScope.History -> R.string.my_activities_history_empty
    }
    val icon = when (scope) {
        MyActivitiesScope.Waitlisted -> Icons.Outlined.Groups
        MyActivitiesScope.History -> Icons.Outlined.History
        else -> Icons.Outlined.CalendarToday
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        Text(stringResource(message), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        when (scope) {
            MyActivitiesScope.Confirmed -> TextButton(onClick = onOpenFeed) {
                Text(stringResource(R.string.my_activities_open_feed))
            }
            MyActivitiesScope.Organized -> TextButton(onClick = onCreateActivity) {
                Text(stringResource(R.string.activity_create))
            }
            else -> Unit
        }
    }
}

@Composable
private fun MyActivitiesErrorMessage(@StringRes message: Int, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(message), textAlign = TextAlign.Center)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.feed_retry)) }
    }
}
