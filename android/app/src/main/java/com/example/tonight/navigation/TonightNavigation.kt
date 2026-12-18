package com.example.tonight.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.example.tonight.feature.auth.presentation.navigation.AuthGraph
import com.example.tonight.feature.auth.presentation.navigation.authGraph
import com.example.tonight.feature.auth.presentation.onboarding.OnboardingScreen
import com.example.tonight.feature.auth.presentation.session.AuthSessionCommand
import com.example.tonight.feature.auth.presentation.session.AuthSessionViewModel
import com.example.tonight.feature.auth.presentation.session.RestoreSessionScreen
import com.example.tonight.feature.auth.presentation.session.messageRes
import kotlinx.serialization.Serializable

@Serializable
private data object Onboarding

@Serializable
private data object MainGraph

@Composable
fun TonightNavigation(authSessionViewModel: AuthSessionViewModel = hiltViewModel()) {
    val sessionState = authSessionViewModel.uiState.collectAsStateWithLifecycle()
    val accountState = authSessionViewModel.account.collectAsStateWithLifecycle()
    val session = sessionState.value
    if (session.isRestoring || session.restoreError != null) {
        RestoreSessionScreen(
            session,
            onRetry = { authSessionViewModel.processCommand(AuthSessionCommand.Restore) },
            onClearSession = { authSessionViewModel.processCommand(AuthSessionCommand.ClearLocalSession) },
        )
        return
    }

    val account = accountState.value
    val target = when {
        account == null -> AuthGraph
        !account.onboardingComplete -> Onboarding
        else -> MainGraph
    }
    val navController = key("tonight-root-main-graph") { rememberNavController() }
    val startDestination = remember { target }

    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val currentTab = when {
        currentDestination?.hasRoute<Feed>() == true -> MainTab.Feed
        currentDestination?.hasRoute<MyActivitiesRoute>() == true -> MainTab.MyActivities
        currentDestination?.hasRoute<ProfileRoute>() == true -> MainTab.Profile
        else -> null
    }

    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (account?.onboardingComplete == true && currentTab != null && !keyboardVisible) {
                TonightBottomBar(
                    selectedTab = currentTab,
                    onTabSelected = { tab ->
                        if (tab != currentTab) {
                            when (tab) {
                                MainTab.Feed -> navController.popBackStack<Feed>(inclusive = false, saveState = true)
                                MainTab.MyActivities -> navController.navigate(MyActivitiesRoute) {
                                    popUpTo<Feed> { saveState = true }
                                    restoreState = true
                                    launchSingleTop = true
                                }
                                MainTab.Profile -> navController.navigate(ProfileRoute) {
                                    popUpTo<Feed> { saveState = true }
                                    restoreState = true
                                    launchSingleTop = true
                                }
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            authGraph(navController)
            composable<Onboarding> {
                if (accountState.value?.onboardingComplete == false) {
                    Box(Modifier.fillMaxSize()) {
                        OnboardingScreen(onFinish = { authSessionViewModel.processCommand(AuthSessionCommand.FinishOnboarding) })
                        sessionState.value.actionError?.let { error ->
                            Surface(modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding()) {
                                Text(
                                    text = stringResource(error.messageRes()),
                                    modifier = Modifier.padding(12.dp),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
            navigation<MainGraph>(startDestination = Feed) {
                feedGraph(navController, accountState, authSessionViewModel)
                activityFormGraph(navController)
                statisticsGraph(navController)
                activityDetailsGraph(navController, accountState)
                profileGraph(navController, accountState, sessionState, authSessionViewModel)
            }
        }
    }

    LaunchedEffect(target) {
        val alreadyInTarget = navController.currentDestination?.hierarchy?.any { it.hasRoute(target::class) }
        if (alreadyInTarget != true) {
            if (target != MainGraph) {
                navController.clearBackStack<MyActivitiesRoute>()
                navController.clearBackStack<ProfileRoute>()
            }
            navController.navigate(target) {
                popUpTo(navController.graph.id)
                launchSingleTop = true
            }
        }
    }
}
