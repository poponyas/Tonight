package com.example.tonight.feature.auth.presentation.registration.interests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.result.CatalogResult
import com.example.tonight.feature.auth.domain.usecase.GetCategoriesUseCase
import com.example.tonight.feature.auth.domain.usecase.GetInterestsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InterestSelectionViewModel @Inject constructor(
    private val getInterestsUseCase: GetInterestsUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InterestSelectionUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadCategories()
    }

    fun processCommand(command: InterestSelectionCommand) {
        when (command) {
            is InterestSelectionCommand.ToggleInterest -> toggleInterest(command.interestId)
            InterestSelectionCommand.RetryCategories -> retryCategories()
            is InterestSelectionCommand.RetryInterests -> retryInterests(command.categoryId)
        }
    }

    private fun retryCategories() {
        if (_uiState.value.categoriesError != null) {
            loadCategories()
        }
    }

    private fun retryInterests(categoryId: Long) {
        val category = _uiState.value.categories.firstOrNull { it.id == categoryId }
        if (category?.interests !is InterestsState.Failed) return

        updateInterestsState(categoryId, InterestsState.Loading)

        viewModelScope.launch {
            loadInterests(categoryId)
        }
    }

    private fun toggleInterest(interestId: Long) {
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

    private fun loadCategories() {
        _uiState.update { state ->
            state.copy(
                isLoadingCategories = true,
                categoriesError = null,
            )
        }

        viewModelScope.launch {
            when (val result = getCategoriesUseCase()) {
                is CatalogResult.Success -> {
                    val categories = result.data.map { category ->
                        InterestCategory(
                            id = category.id,
                            name = category.name,
                        )
                    }

                    _uiState.update { state ->
                        state.copy(
                            categories = categories,
                            isLoadingCategories = false,
                        )
                    }

                    for (category in categories) {
                        loadInterests(category.id)
                    }
                }

                is CatalogResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoadingCategories = false,
                            categoriesError = result,
                        )
                    }
                }
            }
        }
    }

    private suspend fun loadInterests(categoryId: Long) {
        val interestsState = when (val result = getInterestsUseCase(categoryId)) {
            is CatalogResult.Success -> InterestsState.Loaded(
                interests = result.data.map { interest ->
                    InterestOption(
                        id = interest.id,
                        name = interest.name,
                    )
                },
            )

            is CatalogResult.Error -> InterestsState.Failed(result)
        }

        updateInterestsState(categoryId, interestsState)
    }

    private fun updateInterestsState(
        categoryId: Long,
        interestsState: InterestsState,
    ) {
        _uiState.update { state ->
            state.copy(
                categories = state.categories.map { category ->
                    if (category.id == categoryId) {
                        category.copy(interests = interestsState)
                    } else {
                        category
                    }
                },
            )
        }
    }
}

sealed interface InterestSelectionCommand {
    data class ToggleInterest(val interestId: Long) : InterestSelectionCommand
    data object RetryCategories : InterestSelectionCommand
    data class RetryInterests(val categoryId: Long) : InterestSelectionCommand
}

data class InterestSelectionUiState(
    val categories: List<InterestCategory> = emptyList(),
    val isLoadingCategories: Boolean = true,
    val categoriesError: CatalogResult.Error? = null,
    val selectedInterestIds: Set<Long> = emptySet(),
) {
    val canFinish: Boolean
        get() = selectedInterestIds.isNotEmpty()
}

data class InterestCategory(
    val id: Long,
    val name: String,
    val interests: InterestsState = InterestsState.Loading,
)

data class InterestOption(
    val id: Long,
    val name: String,
)

sealed interface InterestsState {
    data object Loading : InterestsState

    data class Loaded(
        val interests: List<InterestOption>,
    ) : InterestsState

    data class Failed(
        val error: CatalogResult.Error,
    ) : InterestsState
}
