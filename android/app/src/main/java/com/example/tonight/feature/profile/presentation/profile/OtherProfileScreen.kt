package com.example.tonight.feature.profile.presentation.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.ui.components.ScreenBackButton

@Composable
fun OtherProfileScreen(onBack: () -> Unit, viewModel: OtherProfileViewModel = hiltViewModel()) {
    val current = viewModel.state.collectAsStateWithLifecycle().value
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenBackButton(onBack = onBack, modifier = Modifier.padding(start = 16.dp))
        when (current) {
            OtherProfileState.Loading -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            OtherProfileState.NotFound -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.other_profile_not_found), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) }
            OtherProfileState.Error -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.profile_load_error), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { viewModel.processCommand(OtherProfileCommand.Load) }) { Text(stringResource(R.string.feed_retry)) }
                }
            }
            is OtherProfileState.Content -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                val profile = current.profile
                ProfileInfo(profile.displayName, profile.city.name, profile.bio, avatarUrl = profile.avatarUrl, showEmptyBio = false)
                ProfileInterests(profile.interests, onEditInterests = null)
            }
        }
    }
}
