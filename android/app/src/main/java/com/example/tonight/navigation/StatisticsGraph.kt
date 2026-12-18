package com.example.tonight.navigation

import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.tonight.feature.catalog.presentation.city.CitySelectionScreen
import com.example.tonight.feature.statistics.presentation.ActivityStatisticsCommand
import com.example.tonight.feature.statistics.presentation.ActivityStatisticsScreen
import com.example.tonight.feature.statistics.presentation.ActivityStatisticsViewModel

fun NavGraphBuilder.statisticsGraph(
    navController: NavHostController,
) {
    composable<ActivityStatisticsRoute> { entry ->
        val viewModel = hiltViewModel<ActivityStatisticsViewModel>(entry)
        val state = viewModel.uiState.collectAsStateWithLifecycle().value
        ActivityStatisticsScreen(
            state = state,
            onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
            onSection = { viewModel.processCommand(ActivityStatisticsCommand.SelectSection(it)) },
            onMonth = { viewModel.processCommand(ActivityStatisticsCommand.ChangeMonth(it)) },
            onPeriod = { viewModel.processCommand(ActivityStatisticsCommand.ChangePeriod(it)) },
            onSelectCity = {
                if (navController.currentBackStackEntry == entry) {
                    navController.navigate(StatisticsCityRoute) { launchSingleTop = true }
                }
            },
            onClearCity = { viewModel.processCommand(ActivityStatisticsCommand.SelectCity(null)) },
            onRetry = { viewModel.processCommand(ActivityStatisticsCommand.Retry) },
        )
    }

    composable<StatisticsCityRoute> { entry ->
        val statisticsEntry = remember(entry) { navController.getBackStackEntry<ActivityStatisticsRoute>() }
        val viewModel = hiltViewModel<ActivityStatisticsViewModel>(statisticsEntry)
        val state = viewModel.uiState.collectAsStateWithLifecycle().value
        CitySelectionScreen(
            selectedCityId = state.cityId,
            onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
            onCitySelected = { city ->
                if (navController.currentBackStackEntry == entry) {
                    viewModel.processCommand(ActivityStatisticsCommand.SelectCity(city))
                    navController.popBackStack()
                }
            },
        )
    }
}
