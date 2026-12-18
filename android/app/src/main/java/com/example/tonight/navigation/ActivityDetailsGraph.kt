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
import com.example.tonight.feature.chat.presentation.ActivityChatCommand
import com.example.tonight.feature.chat.presentation.ActivityChatRoute
import com.example.tonight.feature.chat.presentation.ActivityChatScreen
import com.example.tonight.feature.chat.presentation.ActivityChatViewModel
import com.example.tonight.feature.feed.presentation.feed.ActivityDetailsCommand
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
                viewModel.processCommand(ActivityDetailsCommand.RefreshDetails)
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
            onRetry = { viewModel.processCommand(ActivityDetailsCommand.RetryDetails) },
            onRefresh = { viewModel.processCommand(ActivityDetailsCommand.RefreshDetails) },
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
            onLoadParticipants = { viewModel.processCommand(ActivityDetailsCommand.LoadParticipants) },
            onParticipationClick = { viewModel.processCommand(ActivityDetailsCommand.OnParticipationClick(accountState.value?.userId)) },
            onConfirmParticipationChange = {
                viewModel.processCommand(ActivityDetailsCommand.ConfirmParticipationChange(accountState.value?.userId))
            },
            onDismissParticipationDialog = { viewModel.processCommand(ActivityDetailsCommand.DismissParticipationDialog) },
            onRequestCancellation = { viewModel.processCommand(ActivityDetailsCommand.RequestCancellation(accountState.value?.userId)) },
            onConfirmCancellation = { viewModel.processCommand(ActivityDetailsCommand.ConfirmCancellation(accountState.value?.userId)) },
            onDismissCancellation = { viewModel.processCommand(ActivityDetailsCommand.DismissCancellation) },
            onExpireCancellation = { viewModel.processCommand(ActivityDetailsCommand.ExpireCancellation) },
        )
    }

    composable<ActivityChatRoute> { entry ->
        if (accountState.value != null) {
            val viewModel = hiltViewModel<ActivityChatViewModel>(entry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            LifecycleResumeEffect(viewModel) {
                viewModel.processCommand(ActivityChatCommand.Start)
                onPauseOrDispose { viewModel.processCommand(ActivityChatCommand.Stop) }
            }
            ActivityChatScreen(
                title = viewModel.activityTitle,
                state = state,
                currentUserId = viewModel.currentUserId,
                onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onReconnect = { viewModel.processCommand(ActivityChatCommand.Reconnect) },
                onLoadOlder = { viewModel.processCommand(ActivityChatCommand.LoadOlder) },
                onLatest = { viewModel.processCommand(ActivityChatCommand.ReturnToLatest) },
                onLoadAuthor = { viewModel.processCommand(ActivityChatCommand.LoadAuthor(it)) },
                onEditDraft = { viewModel.processCommand(ActivityChatCommand.EditDraft(it)) },
                onSend = { viewModel.processCommand(ActivityChatCommand.Send) },
            )
        }
    }
}
