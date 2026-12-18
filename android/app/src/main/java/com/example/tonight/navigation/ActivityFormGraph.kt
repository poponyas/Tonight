package com.example.tonight.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.tonight.R
import com.example.tonight.feature.catalog.presentation.city.CitySelectionScreen
import com.example.tonight.feature.feed.presentation.activity_form.ActivityFormScreen
import com.example.tonight.feature.feed.presentation.activity_form.CreateActivityCommand
import com.example.tonight.feature.feed.presentation.activity_form.CreateActivityViewModel
import com.example.tonight.feature.feed.presentation.activity_form.EditActivityCommand
import com.example.tonight.feature.feed.presentation.activity_form.EditActivityScreen
import com.example.tonight.feature.feed.presentation.activity_form.EditActivityUiState
import com.example.tonight.feature.feed.presentation.activity_form.EditActivityViewModel
import com.example.tonight.ui.components.DiscardChangesDialog

fun NavGraphBuilder.activityFormGraph(
    navController: NavHostController,
) {
    composable<CreateActivityRoute> { entry ->
        val viewModel = hiltViewModel<CreateActivityViewModel>(entry)
        val state = viewModel.uiState.collectAsStateWithLifecycle().value
        val activityId = state.savedActivityId
        val onBack = {
            if (!viewModel.uiState.value.isLocked && navController.currentBackStackEntry == entry) {
                navController.popBackStack()
            }
        }

        val discard = rememberSaveable { mutableStateOf(false) }
        val requestBack: () -> Unit = {
            if (!viewModel.uiState.value.isLocked) {
                if (viewModel.hasUnsavedChanges()) discard.value = true else onBack()
            }
        }
        BackHandler(onBack = requestBack)
        if (discard.value) {
            DiscardChangesDialog(onConfirm = onBack, onDismiss = { discard.value = false })
        }
        LaunchedEffect(activityId) {
            if (activityId != null && navController.currentBackStackEntry == entry) {
                navController.navigate(ActivityDetailsRoute(activityId)) {
                    popUpTo<CreateActivityRoute> { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
        ActivityFormScreen(
            title = R.string.activity_create_title,
            submitLabel = R.string.activity_create,
            state = state,
            onDraftChange = { viewModel.processCommand(CreateActivityCommand.UpdateDraft(it)) },
            onSelectCity = {
                if (!viewModel.uiState.value.isLocked && navController.currentBackStackEntry == entry) {
                    navController.navigate(CreateActivityCityRoute) { launchSingleTop = true }
                }
            },
            onRetryCity = { viewModel.processCommand(CreateActivityCommand.LoadProfileCity) },
            onRetryCategories = { viewModel.processCommand(CreateActivityCommand.LoadCategories) },
            onRetryInterests = { viewModel.processCommand(CreateActivityCommand.RetryInterests) },
            onSubmit = { viewModel.processCommand(CreateActivityCommand.Submit) },
            onBack = requestBack,
        )
    }

    composable<CreateActivityCityRoute> { entry ->
        val formEntry = remember(entry) { navController.getBackStackEntry<CreateActivityRoute>() }
        val viewModel = hiltViewModel<CreateActivityViewModel>(formEntry)
        val state = viewModel.uiState.collectAsStateWithLifecycle().value
        CitySelectionScreen(
            selectedCityId = state.draft.city?.id,
            onBack = {
                if (navController.currentBackStackEntry == entry) navController.popBackStack()
            },
            onCitySelected = { city ->
                if (navController.currentBackStackEntry == entry) {
                    viewModel.processCommand(CreateActivityCommand.UpdateDraft { it.copy(city = city) })
                    navController.popBackStack()
                }
            },
        )
    }

    composable<EditActivityRoute> { entry ->
        val viewModel = hiltViewModel<EditActivityViewModel>(entry)
        val state = viewModel.uiState.collectAsStateWithLifecycle().value
        val savedActivityId = (state as? EditActivityUiState.Content)?.form?.savedActivityId
        LaunchedEffect(savedActivityId) {
            if (savedActivityId != null && navController.currentBackStackEntry == entry) {
                navController.previousBackStackEntry?.savedStateHandle?.set(ACTIVITY_EDIT_SAVED, true)
                navController.popBackStack()
            }
        }
        EditActivityScreen(
            state = state,
            onDraftChange = { viewModel.processCommand(EditActivityCommand.UpdateDraft(it)) },
            onSelectCity = {
                if (navController.currentBackStackEntry == entry) {
                    navController.navigate(EditActivityCityRoute) { launchSingleTop = true }
                }
            },
            onRetryActivity = { viewModel.processCommand(EditActivityCommand.RetryActivity) },
            onRetryInterests = { viewModel.processCommand(EditActivityCommand.RetryInterests) },
            onSubmit = { viewModel.processCommand(EditActivityCommand.Submit) },
            onBack = {
                if (navController.currentBackStackEntry == entry) navController.popBackStack()
            },
        )
    }

    composable<EditActivityCityRoute> { entry ->
        val formEntry = remember(entry) { navController.getBackStackEntry<EditActivityRoute>() }
        val viewModel = hiltViewModel<EditActivityViewModel>(formEntry)
        val state = viewModel.uiState.collectAsStateWithLifecycle().value as? EditActivityUiState.Content
        CitySelectionScreen(
            selectedCityId = state?.form?.draft?.city?.id,
            onBack = {
                if (navController.currentBackStackEntry == entry) navController.popBackStack()
            },
            onCitySelected = { city ->
                if (navController.currentBackStackEntry == entry) {
                    viewModel.processCommand(EditActivityCommand.UpdateDraft { draft ->
                        if (draft.city?.id == city.id) draft else draft.copy(city = city)
                    })
                    navController.popBackStack()
                }
            },
        )
    }
}
