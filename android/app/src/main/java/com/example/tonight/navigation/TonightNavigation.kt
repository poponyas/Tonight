package com.example.tonight.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.navigation.AuthGraph
import com.example.tonight.feature.auth.presentation.navigation.authGraph
import com.example.tonight.feature.auth.presentation.onboarding.OnboardingScreen
import com.example.tonight.feature.auth.presentation.session.AuthSessionViewModel
import com.example.tonight.feature.auth.presentation.session.RestoreSessionScreen
import com.example.tonight.feature.auth.presentation.session.messageRes
import com.example.tonight.feature.feed.presentation.FeedScreen
import com.example.tonight.feature.profile.presentation.profile.ProfileScreen
import kotlinx.serialization.Serializable

@Serializable
private data object Onboarding

@Serializable
private data object MainGraph

@Serializable
private data object Feed

@Serializable
private data object ProfileRoute

@Serializable
private data object SettingsRoute

@Composable
fun TonightNavigation(authSessionViewModel: AuthSessionViewModel = hiltViewModel()) {
    val sessionState = authSessionViewModel.uiState.collectAsStateWithLifecycle()
    val accountState = authSessionViewModel.account.collectAsStateWithLifecycle()
    val session = sessionState.value
    if (session.isRestoring || session.restoreError != null) {
        RestoreSessionScreen(session, onRetry = authSessionViewModel::restore)
        return
    }

    val account = accountState.value
    val target = when {
        account == null -> AuthGraph
        !account.onboardingComplete -> Onboarding
        else -> MainGraph
    }
    // Back stacks saved before the split contain routes from a different graph.
    val navController = key("tonight-root-main-graph") { rememberNavController() }
    val startDestination = remember { target }

    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val currentTab = when {
        currentDestination?.hasRoute<Feed>() == true -> MainTab.Feed
        currentDestination?.hasRoute<ProfileRoute>() == true -> MainTab.Profile
        currentDestination?.hasRoute<SettingsRoute>() == true -> MainTab.Settings
        else -> null
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (account?.onboardingComplete == true && currentTab != null) {
                TonightBottomBar(
                    selectedTab = currentTab,
                    onTabSelected = { tab ->
                        if (tab != currentTab) {
                            when (tab) {
                                MainTab.Feed -> navController.popBackStack<Feed>(inclusive = false)
                                MainTab.Profile -> navController.navigate(ProfileRoute) {
                                    popUpTo<Feed>()
                                    launchSingleTop = true
                                }
                                MainTab.Settings -> navController.navigate(SettingsRoute) {
                                    popUpTo<Feed>()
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
                        OnboardingScreen(onFinish = authSessionViewModel::finishOnboarding)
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
                composable<Feed> {
                    if (accountState.value?.onboardingComplete == true) {
                        FeedScreen(
                            isLoggingOut = sessionState.value.isWorking,
                            errorMessage = sessionState.value.actionError?.let { stringResource(it.messageRes()) },
                            onLogout = authSessionViewModel::logout,
                        )
                    }
                }
                composable<ProfileRoute> {
                    if (accountState.value?.onboardingComplete == true) {
                        ProfileScreen(
                            onEditProfile = {},
                            onEditInterests = {},
                            modifier = Modifier.safeDrawingPadding(),
                        )
                    }
                }
                composable<SettingsRoute> {
                    if (accountState.value?.onboardingComplete == true) {
                        Box(
                            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.main_tab_settings),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(target) {
        val alreadyInTarget = navController.currentDestination?.hierarchy?.any { it.hasRoute(target::class) }
        if (alreadyInTarget != true) {
            navController.navigate(target) {
                popUpTo(navController.graph.id)
                launchSingleTop = true
            }
        }
    }
}
