package com.example.tonight.feature.feed.presentation.feed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityParticipant
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.domain.usecase.GetActivityDetailsUseCase
import com.example.tonight.feature.feed.domain.usecase.GetActivityParticipantsUseCase
import com.example.tonight.navigation.ActivityDetailsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ensureActive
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
        loadDetails()
    }

    fun retryDetails() {
        if (_uiState.value == ActivityDetailsUiState.Error) loadDetails()
    }

    private fun loadDetails() {
        _uiState.value = ActivityDetailsUiState.Loading
        viewModelScope.launch {
            val result = getActivityDetailsUseCase(activityId)
            ensureActive()
            _uiState.value = when (result) {
                is ActivityResult.Success -> ActivityDetailsUiState.Content(result.data)
                ActivityResult.Error.NotFound -> ActivityDetailsUiState.NotFound
                is ActivityResult.Error -> ActivityDetailsUiState.Error
            }
            if (result is ActivityResult.Success) loadParticipants()
        }
    }

    fun loadParticipants() {
        val state = _participants.value
        val offset = state.nextOffset ?: return
        if (state.isLoading) return

        _participants.value = state.copy(isLoading = true, hasError = false)
        viewModelScope.launch {
            val result = getActivityParticipantsUseCase(activityId, limit = 20, offset = offset)
            ensureActive()
            _participants.value = when (result) {
                is ActivityResult.Success -> {
                    val page = result.data
                    ActivityParticipantsUiState(
                        items = (state.items + page.items).distinctBy { it.userId },
                        nextOffset = if (page.hasMore) page.offset + page.limit else null,
                    )
                }
                is ActivityResult.Error -> state.copy(isLoading = false, hasError = true)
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
