package com.example.tonight.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.tonight.feature.auth.domain.session.ActiveAccount
import com.example.tonight.feature.auth.presentation.session.AuthSessionViewModel
import com.example.tonight.feature.catalog.presentation.city.CitySelectionScreen
import com.example.tonight.feature.feed.presentation.category.CategoryCommand
import com.example.tonight.feature.feed.presentation.category.CategoryRoute
import com.example.tonight.feature.feed.presentation.category.CategoryScreen
import com.example.tonight.feature.feed.presentation.category.CategoryViewModel
import com.example.tonight.feature.feed.presentation.feed.FeedCommand
import com.example.tonight.feature.feed.presentation.feed.FeedScreen
import com.example.tonight.feature.feed.presentation.feed.FeedViewModel
import com.example.tonight.feature.feed.presentation.filters.ActivityDate
import com.example.tonight.feature.feed.presentation.my_activities.MyActivitiesCommand
import com.example.tonight.feature.feed.presentation.my_activities.MyActivitiesScreen
import com.example.tonight.feature.feed.presentation.my_activities.MyActivitiesViewModel

fun NavGraphBuilder.feedGraph(
    navController: NavHostController,
    accountState: State<ActiveAccount?>,
    authSessionViewModel: AuthSessionViewModel,
) {
    composable<Feed> { entry ->
        val feedAccount = accountState.value
        if (feedAccount?.onboardingComplete == true) {
            val userId = feedAccount.userId
            val canOpenAdmin = remember(userId) { mutableStateOf(false) }
            LaunchedEffect(entry, userId) {
                entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    canOpenAdmin.value = false
                    canOpenAdmin.value = authSessionViewModel.hasAdminAccess(userId)
                }
            }
            val feedViewModel = hiltViewModel<FeedViewModel>()
            val feedState = feedViewModel.uiState.collectAsStateWithLifecycle().value
            LifecycleResumeEffect(feedViewModel) {
                feedViewModel.processCommand(FeedCommand.RefreshRecommendationsIfStale)
                onPauseOrDispose { }
            }
            FeedScreen(
                uiState = feedState,
                onRetry = { feedViewModel.processCommand(FeedCommand.Retry) },
                onRetrySection = { feedViewModel.processCommand(FeedCommand.RetrySection(it)) },
                onRetryRecommendations = { feedViewModel.processCommand(FeedCommand.LoadRecommendations) },
                onOpenAdminStatistics = if (canOpenAdmin.value) {
                    {
                        navController.navigate(ActivityStatisticsRoute(admin = true)) { launchSingleTop = true }
                    }
                } else {
                    null
                },
                onCreateActivity = {
                    navController.navigate(CreateActivityRoute) { launchSingleTop = true }
                },
                onSearchChanged = { feedViewModel.processCommand(FeedCommand.ChangeSearch(it)) },
                onApplyFilters = { feedViewModel.processCommand(FeedCommand.ApplyFilters(it)) },
                onSelectCity = {
                    navController.navigate(FeedCityRoute) { launchSingleTop = true }
                },
                onOpenCategory = { category ->
                    val city = feedState.city
                    val query = feedState.query
                    if (city != null && query != null) {
                        navController.navigate(
                            CategoryRoute(
                                categoryId = category.id,
                                categoryName = category.name,
                                cityName = city.name,
                                cityId = query.cityId,
                                cityTimeZone = city.timeZone,
                                search = query.search,
                                interestId = query.interestId?.toString(),
                                sort = query.sort,
                                startsFrom = query.startsFrom,
                                startsTo = query.startsTo,
                                interestName = feedState.filters.interest?.name,
                                relativeDate = when (feedState.filters.date) {
                                    ActivityDate.Today -> "today"
                                    ActivityDate.Weekend -> "weekend"
                                    else -> null
                                },
                            )
                        ) { launchSingleTop = true }
                    }
                },
                onActivityClick = { activityId ->
                    navController.navigate(ActivityDetailsRoute(activityId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }

    composable<FeedCityRoute> { entry ->
        if (accountState.value?.onboardingComplete == true) {
            val feedEntry = remember(entry) { navController.getBackStackEntry<Feed>() }
            val viewModel: FeedViewModel = hiltViewModel(feedEntry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            CitySelectionScreen(
                selectedCityId = state.city?.id,
                onBack = {
                    if (navController.currentBackStackEntry == entry) {
                        navController.popBackStack()
                    }
                },
                onCitySelected = { city ->
                    if (navController.currentBackStackEntry == entry) {
                        viewModel.processCommand(FeedCommand.SelectCity(city))
                        navController.popBackStack()
                    }
                },
            )
        }
    }

    composable<CategoryRoute> { entry ->
        if (accountState.value?.onboardingComplete == true) {
            val viewModel = hiltViewModel<CategoryViewModel>(entry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            CategoryScreen(
                state = state,
                onBack = {
                    if (navController.currentBackStackEntry == entry) {
                        navController.popBackStack()
                    }
                },
                onRetry = { viewModel.processCommand(CategoryCommand.Retry) },
                onLoadMore = { viewModel.processCommand(CategoryCommand.LoadMore) },
                onSearchChanged = { viewModel.processCommand(CategoryCommand.ChangeSearch(it)) },
                onApplyFilters = { viewModel.processCommand(CategoryCommand.ApplyFilters(it)) },
                onResetSearchAndFilters = { viewModel.processCommand(CategoryCommand.ResetSearchAndFilters) },
                onActivityClick = { activityId ->
                    navController.navigate(ActivityDetailsRoute(activityId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }

    composable<MyActivitiesRoute> { entry ->
        if (accountState.value?.onboardingComplete == true) {
            val viewModel = hiltViewModel<MyActivitiesViewModel>(entry)
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            MyActivitiesScreen(
                state = state,
                onScopeSelected = { viewModel.processCommand(MyActivitiesCommand.SelectScope(it)) },
                onActivityClick = { activityId ->
                    navController.navigate(ActivityDetailsRoute(activityId)) {
                        launchSingleTop = true
                    }
                },
                onLoadMore = { viewModel.processCommand(MyActivitiesCommand.LoadMore) },
                onRetry = { viewModel.processCommand(MyActivitiesCommand.Retry) },
                onOpenFeed = { navController.popBackStack<Feed>(inclusive = false, saveState = true) },
                onOpenStatistics = {
                    navController.navigate(ActivityStatisticsRoute()) { launchSingleTop = true }
                },
            )
        }
    }
}
