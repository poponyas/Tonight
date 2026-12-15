package com.example.tonight.feature.auth.presentation.navigation

import android.widget.Toast
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.login.LoginScreen
import com.example.tonight.feature.auth.presentation.recovery.ForgotPasswordScreen
import com.example.tonight.feature.auth.presentation.recovery.PasswordRecoveryViewModel
import com.example.tonight.feature.auth.presentation.recovery.RecoveryCodeScreen
import kotlinx.serialization.Serializable

@Serializable
data object AuthGraph

@Serializable
data object Login

@Serializable
private data object ForgotPassword

@Serializable
private data class RecoveryCode(val email: String)

fun NavGraphBuilder.authGraph(navController: NavHostController) {
    navigation<AuthGraph>(startDestination = Login) {
        composable<Login> {
            LoginScreen(
                onForgotPassword = {
                    navController.navigate(ForgotPassword) { launchSingleTop = true }
                },
                onSignUp = {
                    navController.navigate(RegistrationGraph) { launchSingleTop = true }
                },
            )
        }

        registrationGraph(navController)

        composable<ForgotPassword> { entry ->
            val graphEntry = remember(entry) { navController.getBackStackEntry<AuthGraph>() }
            ForgotPasswordScreen(
                onBack = { navController.popBackStack() },
                onCodeSent = { email ->
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(RecoveryCode(email)) { launchSingleTop = true }
                    }
                },
                viewModel = hiltViewModel<PasswordRecoveryViewModel>(graphEntry),
            )
        }

        composable<RecoveryCode> { entry ->
            val graphEntry = remember(entry) { navController.getBackStackEntry<AuthGraph>() }
            val context = LocalContext.current
            RecoveryCodeScreen(
                email = entry.toRoute<RecoveryCode>().email,
                onBack = { navController.popBackStack() },
                onSuccess = {
                    navController.popBackStack(Login, inclusive = false)
                    Toast.makeText(context, R.string.auth_recovery_saved, Toast.LENGTH_SHORT).show()
                },
                viewModel = hiltViewModel<PasswordRecoveryViewModel>(graphEntry),
            )
        }
    }
}
