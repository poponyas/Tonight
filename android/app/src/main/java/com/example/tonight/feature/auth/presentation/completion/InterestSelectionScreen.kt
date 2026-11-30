package com.example.tonight.feature.auth.presentation.completion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.components.AuthBackButton
import com.example.tonight.feature.auth.presentation.components.AuthPrimaryButton
import com.example.tonight.ui.theme.TonightTheme

private val SelectedInterestBackground = Color(0xFFE4F1E8)
private val SelectedInterestContent = Color(0xFF236447)

@Composable
fun InterestSelectionScreen(
    onBack: () -> Unit,
    onFinish: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InterestSelectionViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    InterestSelectionContent(
        state = state,
        onToggleInterest = viewModel::toggleInterest,
        onBack = onBack,
        onFinish = onFinish,
        modifier = modifier
    )
}

@Composable
private fun InterestSelectionContent(
    state: InterestSelectionUiState,
    onToggleInterest: (Long) -> Unit,
    onBack: () -> Unit,
    onFinish: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Spacer(Modifier.height(16.dp))
                        RegistrationStepHeader(
                            title = stringResource(R.string.auth_interest_selection_title),
                            description = stringResource(R.string.auth_interest_selection_description)
                        )
                        Spacer(Modifier.height(24.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            state.categories.forEach { category ->
                                InterestCategoryContent(category, state.selectedInterestIds, onToggleInterest)
                            }
                        }
                    }
                    AuthPrimaryButton(
                        text = stringResource(R.string.auth_interest_selection_finish),
                        onClick = { onFinish(state.selectedInterestIds) },
                        enabled = state.canFinish,
                        modifier = Modifier.padding(top = 16.dp, bottom = 24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InterestCategoryContent(
    category: InterestCategory,
    selectedInterestIds: Set<Long>,
    onToggleInterest: (Long) -> Unit
) {
    Column {
        Text(
            text = stringResource(category.titleRes),
            style = MaterialTheme.typography.labelLarge
        )
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            category.interests.forEach { interest ->
                InterestChip(
                    name = stringResource(interest.nameRes),
                    selected = interest.id in selectedInterestIds,
                    onClick = { onToggleInterest(interest.id) }
                )
            }
        }
    }
}

@Composable
private fun InterestChip(name: String, selected: Boolean, onClick: () -> Unit) {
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
                    modifier = Modifier.size(14.dp)
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfaceVariant,
            labelColor = colors.onSurface,
            selectedContainerColor = SelectedInterestBackground,
            selectedLabelColor = SelectedInterestContent,
            selectedLeadingIconColor = SelectedInterestContent
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.outline,
            selectedBorderColor = SelectedInterestContent
        )
    )
}
