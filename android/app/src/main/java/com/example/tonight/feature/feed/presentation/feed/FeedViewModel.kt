package com.example.tonight.feature.feed.presentation.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.feature.feed.domain.result.ActivitiesResult
import com.example.tonight.feature.feed.domain.usecase.GetActivitiesUseCase
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.GetProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val getActivitiesUseCase: GetActivitiesUseCase,
    private val getProfileUseCase: GetProfileUseCase
): ViewModel() {

    private val _uiState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val uiState = _uiState.asStateFlow()

    init {
        load()
    }

    fun retry() {
        if (_uiState.value == FeedUiState.Error) load()
    }

    private fun load() {
        _uiState.value = FeedUiState.Loading
        viewModelScope.launch {
            val cityId = when (val result = getProfileUseCase()) {
                is ProfileResult.Success -> result.profile.city.id
                is ProfileResult.Error -> {
                    _uiState.value = FeedUiState.Error
                    return@launch
                }
            }

            val result = getActivitiesUseCase(cityId = cityId, limit = 1, offset = 0)

            _uiState.value = when (result) {
                is ActivitiesResult.Success -> {
                    val firstActivity = result.data.items.firstOrNull()
                    if (firstActivity == null) {
                        FeedUiState.Empty
                    } else {
                        FeedUiState.Content(firstActivity)
                    }
                }
                is ActivitiesResult.Error -> FeedUiState.Error
            }
        }
    }
}

sealed interface FeedUiState {
    data object Loading : FeedUiState
    data object Empty : FeedUiState
    data object Error : FeedUiState
    data class Content(val activity: ActivityListItem) : FeedUiState
}
