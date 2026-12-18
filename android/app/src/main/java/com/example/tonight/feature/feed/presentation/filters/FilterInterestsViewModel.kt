package com.example.tonight.feature.feed.presentation.filters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import com.example.tonight.feature.catalog.domain.usecase.GetInterestsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FilterInterestsViewModel @Inject constructor(
    private val getInterestsUseCase: GetInterestsUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(FilterInterestsUiState())
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun processCommand(command: FilterInterestsCommand) {
        when (command) {
            is FilterInterestsCommand.Load -> load(command.categoryId)
        }
    }

    private fun load(categoryId: Long?) {
        loadJob?.cancel()
        _uiState.value = FilterInterestsUiState(categoryId = categoryId, isLoading = categoryId != null)
        if (categoryId == null) return

        loadJob = viewModelScope.launch {
            val result = getInterestsUseCase(categoryId)
            ensureActive()
            _uiState.value = when (result) {
                is CatalogResult.Success -> FilterInterestsUiState(
                    categoryId = categoryId,
                    interests = result.data.filter { it.isActive },
                )
                is CatalogResult.Error -> FilterInterestsUiState(categoryId = categoryId, hasError = true)
            }
        }
    }
}

data class FilterInterestsUiState(
    val categoryId: Long? = null,
    val interests: List<Interest> = emptyList(),
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)

sealed interface FilterInterestsCommand {
    data class Load(val categoryId: Long?) : FilterInterestsCommand
}
