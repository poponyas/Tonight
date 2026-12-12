package com.example.tonight.feature.feed.presentation.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.feature.feed.domain.result.ActivitiesResult
import com.example.tonight.feature.feed.domain.usecase.GetActivitiesUseCase
import com.example.tonight.feature.feed.presentation.filters.ActivityFilters
import com.example.tonight.feature.feed.presentation.filters.SEARCH_DELAY_MS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PAGE_SIZE = 20

@HiltViewModel
internal class CategoryViewModel @Inject constructor(
    private val getActivitiesUseCase: GetActivitiesUseCase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<CategoryRoute>()
    private var pageJob: Job? = null
    private val _uiState = MutableStateFlow(
        CategoryUiState(
            categoryName = route.categoryName,
            cityName = route.cityName,
            categoryId = route.categoryId,
            query = route.toQuery(),
            searchText = route.search.orEmpty(),
            filters = route.toFilters(),
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        loadPage()
    }

    fun changeSearch(text: String) {
        val state = _uiState.value
        _uiState.value = state.copy(searchText = text)
        if (state.searchText.trim() != text.trim()) restart(debounce = true)
    }

    fun applyFilters(filters: ActivityFilters) {
        val state = _uiState.value
        _uiState.value = state.copy(filters = filters)
        restart()
    }

    private fun restart(debounce: Boolean = false) {
        pageJob?.cancel()
        val state = _uiState.value
        _uiState.value = state.copy(
            items = emptyList(),
            query = state.filters.toQuery(route.cityId, state.searchText),
            nextOffset = 0,
            isLoading = false,
            hasError = false,
        )
        loadPage(debounce)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.items.isNotEmpty() && !state.hasError) loadPage()
    }

    fun retry() {
        if (_uiState.value.hasError) loadPage()
    }

    private fun loadPage(debounce: Boolean = false) {
        val state = _uiState.value
        val offset = state.nextOffset ?: return
        if (state.isLoading) return

        _uiState.value = state.copy(isLoading = true, hasError = false)
        pageJob = viewModelScope.launch {
            if (debounce) delay(SEARCH_DELAY_MS)
            val result = getActivitiesUseCase(
                query = state.query,
                categoryId = route.categoryId,
                limit = PAGE_SIZE,
                offset = offset,
            )
            ensureActive()
            // The input can change without altering the trimmed search sent to the server.
            val current = _uiState.value
            _uiState.value = when (result) {
                is ActivitiesResult.Success -> {
                    val page = result.data
                    val nextOffset = page.offset.toLong() + page.limit
                    if (page.offset != offset || (page.hasMore &&
                            (page.items.isEmpty() || nextOffset <= offset || nextOffset > Int.MAX_VALUE))
                    ) {
                        current.copy(isLoading = false, hasError = true)
                    } else {
                        current.copy(
                            items = (state.items + page.items).distinctBy { it.id },
                            nextOffset = if (page.hasMore) nextOffset.toInt() else null,
                            isLoading = false,
                            hasError = false,
                        )
                    }
                }
                is ActivitiesResult.Error -> current.copy(isLoading = false, hasError = true)
            }
        }
    }
}

internal data class CategoryUiState(
    val categoryName: String,
    val cityName: String,
    val categoryId: Long,
    val query: ActivityCatalogQuery,
    val searchText: String,
    val filters: ActivityFilters,
    val items: List<ActivityListItem> = emptyList(),
    val nextOffset: Int? = 0,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)
