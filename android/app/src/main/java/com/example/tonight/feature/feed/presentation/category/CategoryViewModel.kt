package com.example.tonight.feature.feed.presentation.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.model.zoneId
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.domain.usecase.GetActivitiesUseCase
import com.example.tonight.feature.feed.presentation.ActivityCatalogUpdates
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
class CategoryViewModel @Inject constructor(
    private val getActivitiesUseCase: GetActivitiesUseCase,
    catalogUpdates: ActivityCatalogUpdates,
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
        viewModelScope.launch {
            catalogUpdates.changes.collect { change ->
                if (change.cityId == route.cityId && change.categoryId == route.categoryId) {
                    loadPage(refresh = true)
                }
            }
        }
    }

    fun processCommand(command: CategoryCommand) {
        when (command) {
            is CategoryCommand.ChangeSearch -> changeSearch(command.text)
            is CategoryCommand.ApplyFilters -> applyFilters(command.filters)
            CategoryCommand.ResetSearchAndFilters -> resetSearchAndFilters()
            CategoryCommand.LoadMore -> loadMore()
            CategoryCommand.Retry -> retry()
        }
    }

    private fun changeSearch(text: String) {
        val state = _uiState.value
        _uiState.value = state.copy(searchText = text)
        if (state.searchText.trim() != text.trim()) restart(debounce = true)
    }

    private fun applyFilters(filters: ActivityFilters) {
        val state = _uiState.value
        _uiState.value = state.copy(filters = filters)
        restart()
    }

    private fun resetSearchAndFilters() {
        _uiState.value = _uiState.value.copy(searchText = "", filters = ActivityFilters())
        restart()
    }

    private fun restart(debounce: Boolean = false) {
        pageJob?.cancel()
        val state = _uiState.value
        _uiState.value = state.copy(
            items = if (debounce) state.items else emptyList(),
            changingSearch = debounce && state.items.isNotEmpty(),
            query = state.filters.toQuery(
                route.cityId, state.searchText, zone = City(route.cityId, route.cityName, "", route.cityTimeZone).zoneId(),
            ),
            nextOffset = 0,
            isLoading = false,
            hasError = false,
            isRefreshing = false,
        )
        loadPage(debounce, refresh = _uiState.value.changingSearch)
    }

    private fun loadMore() {
        val state = _uiState.value
        if (state.items.isNotEmpty() && !state.hasError) loadPage()
    }

    private fun retry() {
        val state = _uiState.value
        if (state.hasError) loadPage(refresh = state.isRefreshing)
    }

    private fun loadPage(debounce: Boolean = false, refresh: Boolean = false) {
        val state = _uiState.value
        val firstOffset = if (refresh) 0 else state.nextOffset ?: return
        if (refresh) {
            pageJob?.cancel()
        } else if (state.isLoading) {
            return
        }

        _uiState.value = state.copy(isLoading = true, hasError = false, isRefreshing = refresh)
        pageJob = viewModelScope.launch {
            if (debounce) delay(SEARCH_DELAY_MS)

            val items = if (refresh) mutableListOf() else state.items.toMutableList()
            var offset: Int? = firstOffset
            while (offset != null) {
                val result = getActivitiesUseCase(
                    query = state.query,
                    categoryId = route.categoryId,
                    limit = PAGE_SIZE,
                    offset = offset,
                )
                ensureActive()
                when (result) {
                    is ActivityResult.Success -> {
                        val page = result.data
                        items.addAll(page.items)
                        offset = if (page.hasMore) page.offset + page.limit else null
                        // Refresh the loaded pages together to keep the current scroll position.
                        if (!refresh || state.changingSearch || items.size >= state.items.size) break
                    }
                    is ActivityResult.Error -> {
                        _uiState.value = _uiState.value.copy(isLoading = false, hasError = true)
                        return@launch
                    }
                }
            }
            // The input can change without altering the trimmed search sent to the server.
            _uiState.value = _uiState.value.copy(
                changingSearch = false,
                items = items.distinctBy { it.id },
                nextOffset = offset,
                isLoading = false,
                hasError = false,
                isRefreshing = false,
            )
        }
    }
}

data class CategoryUiState(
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
    val changingSearch: Boolean = false,
    val isRefreshing: Boolean = false,
)

sealed interface CategoryCommand {
    data class ChangeSearch(val text: String) : CategoryCommand
    data class ApplyFilters(val filters: ActivityFilters) : CategoryCommand
    data object ResetSearchAndFilters : CategoryCommand
    data object LoadMore : CategoryCommand
    data object Retry : CategoryCommand
}
