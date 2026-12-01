package com.example.tonight

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import com.example.tonight.feature.auth.presentation.completion.CitySelectionScreen
import com.example.tonight.feature.auth.presentation.completion.InterestSelectionScreen
import com.example.tonight.feature.auth.presentation.completion.RegistrationCity
import com.example.tonight.feature.auth.presentation.completion.RegistrationProfileCommand
import com.example.tonight.feature.auth.presentation.completion.RegistrationProfileScreen
import com.example.tonight.feature.auth.presentation.completion.RegistrationProfileViewModel
import com.example.tonight.feature.auth.presentation.onboarding.OnboardingScreen
import com.example.tonight.ui.theme.TonightTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TonightTheme {
                RegistrationCompletionDemo(onExit = ::finish)
            }
        }
    }
}

private enum class CompletionStep {
    Profile,
    City,
    Interests,
    Onboarding,
    Feed,
}

@Composable
private fun RegistrationCompletionDemo(
    onExit: () -> Unit,
    profileViewModel: RegistrationProfileViewModel = hiltViewModel(),
) {
    var step by rememberSaveable { mutableStateOf(CompletionStep.Profile) }
    val returnToProfile = { step = CompletionStep.Profile }

    BackHandler(enabled = step == CompletionStep.City, onBack = returnToProfile)

    when (step) {
        CompletionStep.Profile -> RegistrationProfileScreen(
            onBack = onExit,
            onSelectCity = { step = CompletionStep.City },
            onContinue = { _, _ -> step = CompletionStep.Interests },
            viewModel = profileViewModel,
        )

        CompletionStep.City -> {
            val profile by profileViewModel.uiState.collectAsStateWithLifecycle()
            CitySelectionScreen(
                onBack = returnToProfile,
                onCitySelected = { city ->
                    profileViewModel.processCommand(
                        RegistrationProfileCommand.SelectCity(RegistrationCity(city.id, city.name)),
                    )
                    returnToProfile()
                },
                selectedCityId = profile.selectedCity?.id,
                viewModel = hiltViewModel(viewModelStoreOwner = rememberViewModelStoreOwner()),
            )
        }

        CompletionStep.Interests -> InterestSelectionScreen(
            onBack = returnToProfile,
            onFinish = { step = CompletionStep.Onboarding },
        )

        CompletionStep.Onboarding -> OnboardingScreen(onFinish = { step = CompletionStep.Feed })

        CompletionStep.Feed -> Surface(color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.feed_title), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
