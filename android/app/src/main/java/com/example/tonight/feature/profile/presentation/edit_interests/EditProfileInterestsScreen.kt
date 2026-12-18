package com.example.tonight.feature.profile.presentation.edit_interests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.catalog.presentation.interests.InterestCatalog
import com.example.tonight.feature.catalog.presentation.interests.InterestChip
import com.example.tonight.feature.catalog.presentation.interests.InterestSelectionCommand
import com.example.tonight.feature.catalog.presentation.interests.InterestSelectionViewModel
import com.example.tonight.feature.catalog.presentation.interests.InterestsState
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.ui.components.BackButtonRow
import com.example.tonight.ui.components.PrimaryButton
import com.example.tonight.ui.components.ScreenTitle

@Composable
fun EditProfileInterestsScreen(
    state: EditProfileInterestsUiState,
    onToggle: (Long) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    catalogViewModel: InterestSelectionViewModel = hiltViewModel(),
) {
    val catalog by catalogViewModel.uiState.collectAsStateWithLifecycle()
    val catalogIds = catalog.categories.flatMap { category ->
        (category.interests as? InterestsState.Loaded)?.interests.orEmpty().map { it.id }
    }.toSet()
    val interestsOutsideCatalog = state.originalInterests.filterNot { it.id in catalogIds }

    BackHandler(enabled = state.isSaving) {}
    Scaffold(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        topBar = {
            BackButtonRow(
                onBack = onBack,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.error?.let { error ->
                    val message = when (error) {
                        ProfileResult.Error.InvalidInput -> R.string.edit_profile_interests_invalid
                        ProfileResult.Error.Connection -> R.string.edit_profile_save_connection
                        else -> R.string.edit_profile_interests_save_error
                    }
                    Text(
                        text = stringResource(message),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                PrimaryButton(
                    text = stringResource(
                        if (state.isSaving) R.string.edit_profile_saving else R.string.edit_profile_save,
                    ),
                    enabled = state.canSave,
                    onClick = onSave,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenTitle(
                text = stringResource(R.string.edit_profile_interests_title),
            )
            if (interestsOutsideCatalog.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.edit_profile_interests_existing),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        interestsOutsideCatalog.forEach { interest ->
                            InterestChip(
                                name = interest.name,
                                selected = interest.id in state.selectedIds,
                                onClick = { onToggle(interest.id) },
                            )
                        }
                    }
                }
            }
            InterestCatalog(
                state = catalog.copy(selectedInterestIds = state.selectedIds),
                onCommand = { command ->
                    if (state.canSave) {
                        when (command) {
                            is InterestSelectionCommand.ToggleInterest -> onToggle(command.interestId)
                            else -> catalogViewModel.processCommand(command)
                        }
                    }
                },
            )
        }
    }
}
