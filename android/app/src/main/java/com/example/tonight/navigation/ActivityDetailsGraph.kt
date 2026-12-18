package com.example.tonight.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.tonight.feature.auth.domain.session.ActiveAccount
import com.example.tonight.feature.chat.presentation.ActivityChatRoute
import com.example.tonight.feature.chat.presentation.ActivityChatScreen
import com.example.tonight.feature.chat.presentation.ActivityChatViewModel
import com.example.tonight.feature.feed.presentation.feed.ActivityDetailsScreen
import com.example.tonight.feature.feed.presentation.feed.ActivityDetailsUiState
import com.example.tonight.feature.feed.presentation.feed.ActivityDetailsViewModel

fun NavGraphBuilder.activityDetailsGraph(
    navController: NavHostController,
    accountState: State<ActiveAccount?>,
) {
    composable<ActivityDetailsRoute> { entry ->
        val viewModel = hiltViewModel<ActivityDetailsViewModel>(entry)
        val state = viewModel.uiState.collectAsStateWithLifecycle().value
        val editSaved = entry.savedStateHandle.getStateFlow(ACTIVITY_EDIT_SAVED, false)
            .collectAsStateWithLifecycle().value
        LaunchedEffect(editSaved) {
            if (editSaved) {
                viewModel.refreshDetails()
                entry.savedStateHandle[ACTIVITY_EDIT_SAVED] = false
            }
        }

        val participants = viewModel.participants.collectAsStateWithLifecycle().value
        ActivityDetailsScreen(
            state = state,
            participants = participants,
            currentUserId = accountState.value?.userId,
            onBack = {
                val content = viewModel.uiState.value as? ActivityDetailsUiState.Content
                if (content?.isBusy != true && navController.currentBackStackEntry == entry) {
                    navController.popBackStack()
                }
            },
            onRetry = viewModel::retryDetails,
            onRefresh = viewModel::refreshDetails,
            onOpenChat = { activityId, title ->
                if (navController.currentBackStackEntry == entry) {
                    navController.navigate(ActivityChatRoute(activityId, title)) { launchSingleTop = true }
                }
            },
            onEdit = { activityId ->
                if (navController.currentBackStackEntry == entry) {
                    navController.navigate(EditActivityRoute(activityId)) { launchSingleTop = true }
                }
            },
            onOpenProfile = { userId ->
                if (accountState.value?.userId != null && userId != accountState.value?.userId && navController.currentBackStackEntry == entry) {
                    navController.navigate(OtherProfileRoute(userId.toString())) { launchSingleTop = true }
                }
            },
            onLoadParticipants = viewModel::loadParticipants,
            onParticipationClick = { viewModel.onParticipationClick(accountState.value?.userId) },
            onConfirmParticipationChange = {
                viewModel.confirmParticipationChange(accountState.value?.userId)
            },
            onDismissParticipationDialog = viewModel::dismissParticipationDialog,
            onRequestCancellation = { viewModel.requestCancellation(accountState.value?.userId) },
            onConfirmCancellation = { viewModel.confirmCancellation(accountState.value?.userId) },
            onDismissCancellation = viewModel::dismissCancellation,
        )
    }

    composable<ActivityChatRoute> { entry ->
        if (accountState.value != null) {
            val viewModel = hiltViewModel<ActivityChatViewModel>(entry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            LifecycleResumeEffect(viewModel) {
                viewModel.start()
                onPauseOrDispose { viewModel.stop() }
            }
            ActivityChatScreen(
                title = viewModel.activityTitle,
                state = state,
                currentUserId = viewModel.currentUserId,
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onReconnect = viewModel::reconnect,
                onLoadOlder = viewModel::loadOlder,
                onLatest = viewModel::returnToLatest,
                onLoadAuthor = viewModel::loadAuthor,
                onEditDraft = viewModel::editDraft,
                onSend = viewModel::send,
            )
        }
    }
}
