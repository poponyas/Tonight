package com.example.tonight.feature.auth.presentation.completion

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import com.example.tonight.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class InterestSelectionViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(InterestSelectionUiState(mockInterestCategories))
    val uiState: StateFlow<InterestSelectionUiState> = _uiState.asStateFlow()

    fun toggleInterest(interestId: Long) {
        _uiState.update { state ->
            val selectedIds = state.selectedInterestIds
            val updatedIds = if (interestId in selectedIds) {
                selectedIds - interestId
            } else {
                selectedIds + interestId
            }
            state.copy(selectedInterestIds = updatedIds)
        }
    }
}

data class InterestSelectionUiState(
    val categories: List<InterestCategory>,
    val selectedInterestIds: Set<Long> = emptySet()
) {
    val canFinish: Boolean
        get() = selectedInterestIds.isNotEmpty()
}

data class InterestCategory(@get:StringRes val titleRes: Int, val interests: List<InterestOption>)

data class InterestOption(val id: Long, @get:StringRes val nameRes: Int)

private val mockInterestCategories = listOf(
    InterestCategory(
        titleRes = R.string.auth_interest_mock_games,
        interests = listOf(
            InterestOption(1L, R.string.auth_interest_mock_board_games),
            InterestOption(2L, R.string.auth_interest_mock_quizzes),
            InterestOption(3L, R.string.auth_interest_mock_chess)
        )
    ),
    InterestCategory(
        titleRes = R.string.auth_interest_mock_outdoors,
        interests = listOf(
            InterestOption(4L, R.string.auth_interest_mock_walking),
            InterestOption(5L, R.string.auth_interest_mock_cycling),
            InterestOption(6L, R.string.auth_interest_mock_running)
        )
    ),
    InterestCategory(
        titleRes = R.string.auth_interest_mock_culture,
        interests = listOf(
            InterestOption(7L, R.string.auth_interest_mock_cinema),
            InterestOption(8L, R.string.auth_interest_mock_exhibitions),
            InterestOption(9L, R.string.auth_interest_mock_concerts)
        )
    )
)
