package com.example.tonight.feature.profile.presentation.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.tonight.R
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.GetOtherProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed interface OtherProfileState {
    data object Loading : OtherProfileState
    data object Error : OtherProfileState
    data object NotFound : OtherProfileState
    data class Content(val profile: Profile) : OtherProfileState
}

@HiltViewModel
class OtherProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getProfile: GetOtherProfileUseCase,
) : ViewModel() {
    private val userId = runCatching { UUID.fromString(savedStateHandle.get<String>("userId")) }.getOrNull()
    private val _state = MutableStateFlow<OtherProfileState>(OtherProfileState.Loading)
    val state = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = OtherProfileState.Loading
            val id = userId
            _state.value = if (id == null) OtherProfileState.NotFound else when (val result = getProfile(id)) {
                is ProfileResult.Success -> OtherProfileState.Content(result.profile)
                ProfileResult.Error.NotFound -> OtherProfileState.NotFound
                is ProfileResult.Error -> OtherProfileState.Error
            }
        }
    }
}

@Composable
fun OtherProfileScreen(onBack: () -> Unit, viewModel: OtherProfileViewModel = hiltViewModel()) {
    val current = viewModel.state.collectAsStateWithLifecycle().value
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 16.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBackIos, stringResource(R.string.auth_code_back))
        }
        when (current) {
            OtherProfileState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            OtherProfileState.NotFound -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.other_profile_not_found)) }
            OtherProfileState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.profile_load_error))
                    TextButton(onClick = viewModel::load) { Text(stringResource(R.string.feed_retry)) }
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
