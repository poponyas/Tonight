package com.example.tonight

import android.app.ProgressDialog.show
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.tonight.feature.auth.presentation.login.LoginScreen
import com.example.tonight.feature.auth.presentation.registration.RegistrationScreen
import com.example.tonight.ui.theme.TonightTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(TRANSPARENT, TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        )
        setContent {
            TonightTheme {
                RegistrationScreen(
                    onRegistrationUnavailable = { showUnavailable(R.string.auth_sign_up_unavailable) },
                    onLogin = { showUnavailable(R.string.auth_login_unavailable) }
                )
//                LoginScreen(
//                    onLoginUnavailable = { showUnavailable(R.string.auth_sign_up_unavailable) },
//                    onSignUp = { showUnavailable(R.string.auth_login_unavailable) },
//                    onForgotPassword = { showUnavailable(R.string.auth_forgot_password) }
//                )
            }
        }
    }

    private fun showUnavailable(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
