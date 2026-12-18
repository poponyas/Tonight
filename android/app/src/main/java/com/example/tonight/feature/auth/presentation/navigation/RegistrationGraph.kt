package com.example.tonight.feature.auth.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.tonight.feature.auth.domain.model.RegistrationAttempt
import com.example.tonight.feature.auth.presentation.registration.RegistrationScreen
import com.example.tonight.feature.auth.presentation.registration.RegistrationViewModel
import com.example.tonight.feature.auth.presentation.registration.interests.InterestSelectionScreen
import com.example.tonight.feature.auth.presentation.registration.interests.RegistrationCompletionCommand
import com.example.tonight.feature.auth.presentation.registration.interests.RegistrationCompletionViewModel
import com.example.tonight.feature.auth.presentation.registration.profile.RegistrationProfileCommand
import com.example.tonight.feature.auth.presentation.registration.profile.RegistrationProfileScreen
import com.example.tonight.feature.auth.presentation.registration.profile.RegistrationProfileViewModel
import com.example.tonight.feature.auth.presentation.registration.verification.EmailVerificationScreen
import com.example.tonight.feature.catalog.presentation.city.CitySelectionScreen
import kotlinx.serialization.Serializable

@Serializable
data object RegistrationGraph

@Serializable
private data object Registration

@Serializable
private data object EmailVerification

@Serializable
private data object Profile

@Serializable
private data object CitySelection

@Serializable
private data object Interests

fun NavGraphBuilder.registrationGraph(
    navController: NavHostController
) {
    val onBack: () -> Unit = {
        navController.popBackStack()
    }
    val onLogin: () -> Unit = {
        navController.popBackStack<Login>(inclusive = false)
    }
    val restart: () -> Unit = {
        navController.popBackStack<Registration>(inclusive = false)
    }

    navigation<RegistrationGraph>(startDestination = Registration) {
        composable<Registration> { entry ->
            RegistrationScreen(
                viewModel = registrationViewModel(navController, entry),
                onCodeSent = {
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(EmailVerification) { launchSingleTop = true }
                    }
                },
                onLogin = onLogin,
            )
        }
        composable<EmailVerification> { entry ->
            WithRegistrationAttempt(navController, entry, restart) { attempt ->
                EmailVerificationScreen(
                    attempt = attempt,
                    onVerified = {
                        if (navController.currentBackStackEntry == entry) {
                            navController.navigate(Profile) {
                                popUpTo<Registration>()
                                launchSingleTop = true
                            }
                        }
                    },
                    onBack = onBack,
                )
            }
        }
        composable<Profile> { entry ->
            WithRegistrationAttempt(navController, entry, restart) {
                RegistrationProfileScreen(
                    onBack = onBack,
                    onSelectCity = {
                        navController.navigate(CitySelection) {
                            launchSingleTop = true
                        }
                    },
                    onContinue = { navController.navigate(Interests) { launchSingleTop = true } },
                )
            }
        }
        composable<CitySelection> { entry ->
            WithRegistrationAttempt(navController, entry, restart) {
                val profile = profileViewModel(navController, entry)
                val state by profile.uiState.collectAsStateWithLifecycle()

                CitySelectionScreen(
                    onBack = onBack,
                    onCitySelected = { city ->
                        profile.processCommand(
                            RegistrationProfileCommand.SelectCity(city)
                        )
                        onBack()
                    },
                    selectedCityId = state.selectedCity?.id,
                )
            }
        }
        composable<Interests> { entry ->
            WithRegistrationAttempt(navController, entry, restart) { attempt ->
                val profile = profileViewModel(navController, entry)
                val viewModel: RegistrationCompletionViewModel = hiltViewModel()
                val completion by viewModel.uiState.collectAsStateWithLifecycle()
                InterestSelectionScreen(
                    onBack = onBack,
                    onFinish = { ids ->
                        viewModel.processCommand(RegistrationCompletionCommand.Submit(
                            attempt.token,
                            profile.uiState.value,
                            ids
                        ))
                    },
                    completion = completion,
                    onRestartRegistration = restart,
                    onLogin = onLogin,
                )
            }
        }
    }
}

@Composable
private fun registrationViewModel(
    navController: NavHostController,
    entry: NavBackStackEntry,
): RegistrationViewModel {
    val graph = remember(entry) {
        navController.getBackStackEntry<RegistrationGraph>()
    }
    return hiltViewModel(graph)
}

@Composable
private fun profileViewModel(
    navController: NavHostController,
    entry: NavBackStackEntry,
): RegistrationProfileViewModel {
    val profile = remember(entry) {
        navController.getBackStackEntry<Profile>()
    }
    return hiltViewModel(profile)
}

@Composable
private fun WithRegistrationAttempt(
    navController: NavHostController,
    entry: NavBackStackEntry,
    restart: () -> Unit,
    content: @Composable (RegistrationAttempt) -> Unit,
) {
    val current =
        registrationViewModel(navController, entry).attempt.collectAsStateWithLifecycle().value
    if (current != null) {
        content(current)
    } else {
        LaunchedEffect(entry) {
            if (navController.currentBackStackEntry == entry) restart()
        }
    }
}
