package com.example.tonight.feature.auth.presentation.navigation

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.login.LoginScreen
import com.example.tonight.feature.auth.presentation.recovery.ForgotPasswordScreen
import com.example.tonight.feature.auth.presentation.recovery.NewPasswordScreen
import com.example.tonight.feature.auth.presentation.recovery.RecoveryCodeScreen
import kotlinx.serialization.Serializable

private const val PASSWORD_RECOVERY_ENABLED = false

@Serializable
data object AuthGraph

@Serializable
data object Login

@Serializable
private data object ForgotPassword

@Serializable
private data class RecoveryCode(val email: String)

@Serializable
private data object NewPassword

fun NavGraphBuilder.authGraph(
    navController: NavHostController
) {
    val onBack: () -> Unit = { navController.popBackStack() }

    navigation<AuthGraph>(
        startDestination = Login
    ) {
        composable<Login> {
            val context = LocalContext.current
            LoginScreen(
                onForgotPassword = {
                    if (PASSWORD_RECOVERY_ENABLED) {
                        navController.navigate(ForgotPassword) {
                            launchSingleTop = true
                        }
                    } else {
                        Toast.makeText(context, R.string.auth_recovery_unavailable, Toast.LENGTH_SHORT).show()
                    }
                },
                onSignUp = { navController.navigate(RegistrationGraph) {
                    launchSingleTop = true
                } },
            )
        }

        registrationGraph(navController)

        composable<ForgotPassword> {
            ForgotPasswordScreen(onBack = onBack)
        }
        composable<RecoveryCode> { entry ->
            RecoveryCodeScreen(email = entry.toRoute<RecoveryCode>().email, onBack = onBack)
        }
        composable<NewPassword> {
            NewPasswordScreen(onBack = onBack)
        }
    }
}
