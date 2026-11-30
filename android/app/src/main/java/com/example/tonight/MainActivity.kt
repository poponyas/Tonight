package com.example.tonight

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.tonight.feature.auth.presentation.login.LoginScreen
import com.example.tonight.feature.auth.presentation.recovery.ForgotPasswordScreen
import com.example.tonight.feature.auth.presentation.recovery.NewPasswordScreen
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
                NewPasswordScreen(
                    onBack = {}
                )
            }
        }
    }

    private fun showUnavailable(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
