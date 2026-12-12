package com.example.tonight.feature.auth.presentation.registration.interests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.result.CatalogResult
import com.example.tonight.feature.auth.presentation.components.AuthTextAction
import com.example.tonight.ui.components.CategoryIllustration

@Composable
internal fun InterestCatalog(
    state: InterestSelectionUiState,
    onCommand: (InterestSelectionCommand) -> Unit,
) {
    when {
        state.isLoadingCategories -> InterestLoading(
            text = stringResource(R.string.auth_interest_selection_loading_categories),
        )

        state.categoriesError != null -> InterestLoadError(
            title = stringResource(R.string.auth_interest_selection_categories_error),
            error = state.categoriesError,
            onRetry = { onCommand(InterestSelectionCommand.RetryCategories) },
        )

        state.categories.isEmpty() -> InterestStatus(
            text = stringResource(R.string.auth_interest_selection_empty_categories),
        )

        else -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            for (category in state.categories) {
                InterestCategoryContent(
                    category = category,
                    selectedInterestIds = state.selectedInterestIds,
                    onCommand = onCommand,
                )
            }
        }
    }
}

@Composable
private fun InterestCategoryContent(
    category: InterestCategory,
    selectedInterestIds: Set<Long>,
    onCommand: (InterestSelectionCommand) -> Unit,
) {
    Column {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIllustration(categoryName = category.name, modifier = Modifier.size(28.dp))
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        when (val interests = category.interests) {
            InterestsState.Loading -> InterestLoading(
                text = stringResource(R.string.auth_interest_selection_loading_interests),
            )

            is InterestsState.Failed -> {
                val title = stringResource(R.string.auth_interest_selection_interests_error)
                val onRetry = { onCommand(InterestSelectionCommand.RetryInterests(category.id)) }
                if (interests.error == CatalogResult.Error.Connection) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        InterestConnectionError(title = title, onRetry = onRetry)
                    }
                } else {
                    InterestLoadError(title = title, error = interests.error, onRetry = onRetry)
                }
            }

            is InterestsState.Loaded -> {
                if (interests.interests.isEmpty()) {
                    InterestStatus(text = stringResource(R.string.auth_interest_selection_empty_interests))
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (interest in interests.interests) {
                            InterestChip(
                                name = interest.name,
                                selected = interest.id in selectedInterestIds,
                                onClick = {
                                    onCommand(
                                        InterestSelectionCommand.ToggleInterest(
                                            interest.id
                                        )
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InterestLoading(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        InterestStatus(text)
    }
}

@Composable
private fun InterestStatus(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun InterestConnectionError(title: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.auth_city_selection_error_connection),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        AuthTextAction(
            text = stringResource(R.string.auth_interest_selection_retry),
            onClick = onRetry,
        )
    }
}

@Composable
private fun InterestLoadError(title: String, error: CatalogResult.Error, onRetry: () -> Unit) {
    val messageRes = when (error) {
        CatalogResult.Error.InvalidRequest -> R.string.auth_interest_selection_error_request
        CatalogResult.Error.Connection -> R.string.auth_interest_selection_error_connection
        CatalogResult.Error.Server -> R.string.auth_interest_selection_error_server
        CatalogResult.Error.InvalidResponse -> R.string.auth_interest_selection_error_response
    }

    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        InterestStatus(stringResource(messageRes))
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.auth_interest_selection_retry))
        }
    }
}

@Composable
internal fun InterestChip(name: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        label = { Text(text = name, style = MaterialTheme.typography.labelMedium) },
        shape = CircleShape,
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfaceVariant,
            labelColor = colors.onSurface,
            selectedContainerColor = colors.tertiaryContainer,
            selectedLabelColor = colors.onTertiaryContainer,
            selectedLeadingIconColor = colors.onTertiaryContainer,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.outline,
            selectedBorderColor = colors.onTertiaryContainer,
        ),
    )
}
