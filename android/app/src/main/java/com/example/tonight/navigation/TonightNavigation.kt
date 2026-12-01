package com.example.tonight.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.tonight.BuildConfig
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.completion.CitySelectionScreen
import com.example.tonight.feature.auth.presentation.completion.InterestSelectionScreen
import com.example.tonight.feature.auth.presentation.completion.RegistrationCity
import com.example.tonight.feature.auth.presentation.completion.RegistrationProfileCommand
import com.example.tonight.feature.auth.presentation.completion.RegistrationProfileScreen
import com.example.tonight.feature.auth.presentation.completion.RegistrationProfileViewModel
import com.example.tonight.feature.auth.presentation.login.LoginScreen
import com.example.tonight.feature.auth.presentation.onboarding.OnboardingScreen
import com.example.tonight.feature.auth.presentation.recovery.ForgotPasswordScreen
import com.example.tonight.feature.auth.presentation.recovery.NewPasswordScreen
import com.example.tonight.feature.auth.presentation.recovery.RecoveryCodeScreen
import com.example.tonight.feature.auth.presentation.registration.RegistrationScreen
import com.example.tonight.feature.auth.presentation.verification.EmailVerificationScreen
import kotlinx.serialization.Serializable

@Serializable
private data object Login

@Serializable
private data object Registration

@Serializable
private data class EmailVerification(val email: String)

@Serializable
private data object ForgotPassword

@Serializable
private data class RecoveryCode(val email: String)

@Serializable
private data object NewPassword

@Serializable
private data object Profile

@Serializable
private data object CitySelection

@Serializable
private data object Interests

@Serializable
private data object Onboarding

@Serializable
private data object Feed

@Composable
fun TonightNavigation() {
    val navController = rememberNavController()
    val context = LocalContext.current
    var demoEnabled by rememberSaveable { mutableStateOf(false) }
    val onBack: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Profile) {
        composable<Login> {
            Box(Modifier.fillMaxSize()) {
                LoginScreen(
                    onLoginUnavailable = {
                        if (BuildConfig.DEBUG && demoEnabled) {
                            navController.navigate(Feed) {
                                popUpTo<Login> { inclusive = true }
                            }
                        } else {
                            Toast.makeText(context, R.string.auth_login_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onForgotPassword = { navController.navigate(ForgotPassword) },
                    onSignUp = { navController.navigate(Registration) },
                )
                if (BuildConfig.DEBUG) {
                    TextButton(
                        onClick = { demoEnabled = !demoEnabled },
                        modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding(),
                    ) {
                        Text(stringResource(if (demoEnabled) R.string.auth_demo_disable else R.string.auth_demo_enable))
                    }
                }
            }
        }

        composable<Registration> {
            RegistrationScreen(
                onRegistrationUnavailable = { email ->
                    if (BuildConfig.DEBUG && demoEnabled) {
                        navController.navigate(EmailVerification(email))
                    } else {
                        Toast.makeText(context, R.string.auth_sign_up_unavailable, Toast.LENGTH_SHORT).show()
                    }
                },
                onLogin = onBack,
            )
        }
        composable<EmailVerification> { entry ->
            EmailVerificationScreen(
                email = entry.toRoute<EmailVerification>().email,
                onBack = onBack,
                onConfirmUnavailable = if (BuildConfig.DEBUG && demoEnabled) {
                    { navController.navigate(Profile) }
                } else null,
            )
        }
        composable<Profile> {
            RegistrationProfileScreen(
                onBack = onBack,
                onSelectCity = { navController.navigate(CitySelection) },
                onContinue = { _, _ -> navController.navigate(Interests) },
            )
        }
        composable<CitySelection> {
            val profileEntry = navController.getBackStackEntry<Profile>()
            val profileViewModel: RegistrationProfileViewModel =
                hiltViewModel(profileEntry)
            val profile by profileViewModel.uiState.collectAsStateWithLifecycle()

            CitySelectionScreen(
                onBack = onBack,
                onCitySelected = { city ->
                    profileViewModel.processCommand(
                        RegistrationProfileCommand.SelectCity(RegistrationCity(city.id, city.name)),
                    )
                    onBack()
                },
                selectedCityId = profile.selectedCity?.id,
            )
        }
        composable<Interests> {
            InterestSelectionScreen(
                onBack = onBack,
                onFinish = {
                    navController.navigate(Onboarding) {
                        popUpTo<Login> { inclusive = true }
                    }
                },
            )
        }
        composable<Onboarding> {
            OnboardingScreen(onFinish = {
                navController.navigate(Feed) {
                    popUpTo<Onboarding> { inclusive = true }
                }
            })
        }

        composable<ForgotPassword> {
            ForgotPasswordScreen(
                onBack = onBack,
                onSendCodeUnavailable = if (BuildConfig.DEBUG && demoEnabled) {
                    { email -> navController.navigate(RecoveryCode(email)) }
                } else null,
            )
        }
        composable<RecoveryCode> { entry ->
            RecoveryCodeScreen(
                email = entry.toRoute<RecoveryCode>().email,
                onBack = onBack,
                onConfirmUnavailable = if (BuildConfig.DEBUG && demoEnabled) {
                    { navController.navigate(NewPassword) }
                } else null,
            )
        }
        composable<NewPassword> {
            NewPasswordScreen(
                onBack = onBack,
                onSaveUnavailable = if (BuildConfig.DEBUG && demoEnabled) {
                    { navController.popBackStack<Login>(inclusive = false) }
                } else null,
            )
        }

        composable<Feed> {
            Surface(color = MaterialTheme.colorScheme.background) {
                Box(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.feed_title), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
