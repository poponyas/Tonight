package com.example.tonight.feature.feed.presentation.feed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityParticipant
import com.example.tonight.feature.feed.domain.result.ActivityDetailsResult
import com.example.tonight.feature.feed.domain.result.ActivityParticipantsResult
import com.example.tonight.feature.feed.domain.usecase.GetActivityDetailsUseCase
import com.example.tonight.feature.feed.domain.usecase.GetActivityParticipantsUseCase
import com.example.tonight.navigation.ActivityDetailsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ActivityDetailsViewModel @Inject constructor(
    private val getActivityDetailsUseCase: GetActivityDetailsUseCase,
    private val getActivityParticipantsUseCase: GetActivityParticipantsUseCase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val activityId = savedStateHandle.toRoute<ActivityDetailsRoute>().activityId

    private val _uiState = MutableStateFlow<ActivityDetailsUiState>(ActivityDetailsUiState.Loading)
    val uiState: StateFlow<ActivityDetailsUiState> = _uiState.asStateFlow()

    private val _participants = MutableStateFlow(ActivityParticipantsUiState())
    internal val participants = _participants.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = when (val result = getActivityDetailsUseCase(activityId)) {
                is ActivityDetailsResult.Success -> ActivityDetailsUiState.Content(result.data)
                ActivityDetailsResult.Error.NotFound -> ActivityDetailsUiState.NotFound
                is ActivityDetailsResult.Error -> ActivityDetailsUiState.Error
            }
            if (_uiState.value is ActivityDetailsUiState.Content) loadParticipants()
        }
    }

    fun loadParticipants() {
        val state = _participants.value
        val offset = state.nextOffset ?: return
        if (state.isLoading) return

        _participants.value = state.copy(isLoading = true, hasError = false)
        viewModelScope.launch {
            _participants.value = when (
                val result = getActivityParticipantsUseCase(activityId, limit = 20, offset = offset)
            ) {
                is ActivityParticipantsResult.Success -> {
                    val page = result.data
                    ActivityParticipantsUiState(
                        items = (state.items + page.items).distinctBy { it.userId },
                        nextOffset = if (page.hasMore) page.offset + page.limit else null,
                    )
                }
                is ActivityParticipantsResult.Error -> state.copy(isLoading = false, hasError = true)
            }
        }
    }
}

sealed interface ActivityDetailsUiState {
    data object Loading : ActivityDetailsUiState
    data object NotFound : ActivityDetailsUiState
    data object Error : ActivityDetailsUiState
    data class Content(val details: ActivityDetails) : ActivityDetailsUiState
}

internal data class ActivityParticipantsUiState(
    val items: List<ActivityParticipant> = emptyList(),
    val nextOffset: Int? = 0,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)
