package com.example.tonight.feature.auth.presentation.registration.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.result.CatalogResult
import com.example.tonight.feature.auth.domain.model.City
import com.example.tonight.feature.auth.domain.usecase.GetCitiesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class CitySelectionViewModel @Inject constructor(
    private val getCities: GetCitiesUseCase,
) : ViewModel() {

    private companion object {
        const val PAGE_SIZE = 20
        const val SEARCH_DELAY_MS = 300L
    }

    private val _uiState = MutableStateFlow(CitySelectionUiState())
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadFirstPage()
    }

    fun processCommand(command: CitySelectionCommand) {
        when (command) {
            is CitySelectionCommand.QueryChanged -> updateQuery(command.query)
            CitySelectionCommand.RetrySearch -> retrySearch()
            CitySelectionCommand.LoadNextPage -> loadNextPage()
        }
    }

    private fun updateQuery(query: String) {
        val previousQuery = _uiState.value.query
        if (previousQuery == query) return

        if (previousQuery.trim() == query.trim()) {
            _uiState.update { it.copy(query = query) }
        } else {
            loadFirstPage(query = query, waitForInput = query.isNotBlank())
        }
    }

    private fun retrySearch() {
        if (_uiState.value.results is CitySearchResults.Failed) {
            loadFirstPage()
        }
    }

    private fun loadNextPage() {
        val state = _uiState.value
        val results = state.results as? CitySearchResults.Loaded ?: return
        if (results.nextPage is CityNextPage.Loading || results.nextPage is CityNextPage.End) return

        _uiState.update { it.copy(results = results.copy(nextPage = CityNextPage.Loading)) }
        loadJob = viewModelScope.launch {
            val page = requestPage(state.query, results.nextOffset)
            val updatedResults = when (page) {
                is CatalogResult.Success -> results.append(page.data)
                is CatalogResult.Error -> results.copy(nextPage = CityNextPage.Failed(page))
            }
            _uiState.update { it.copy(results = updatedResults) }
        }
    }

    private fun loadFirstPage(
        query: String = _uiState.value.query,
        waitForInput: Boolean = false
    ) {
        loadJob?.cancel()
        _uiState.value = CitySelectionUiState(query = query)

        loadJob = viewModelScope.launch {
            if (waitForInput) delay(SEARCH_DELAY_MS.milliseconds)

            val results = when (
                val page = requestPage(query, offset = 0)
            ) {
                is CatalogResult.Success -> CitySearchResults.Loaded().append(page.data)
                is CatalogResult.Error -> CitySearchResults.Failed(page)
            }
            _uiState.update {
                it.copy(results = results)
            }
        }
    }

    private suspend fun requestPage(query: String, offset: Long): CatalogResult<City> {
        val page = getCities(
            search = query.trim().ifEmpty { null },
            limit = PAGE_SIZE,
            offset = offset,
        )
        currentCoroutineContext().ensureActive()
        return page
    }

    private fun CitySearchResults.Loaded.append(page: List<City>): CitySearchResults.Loaded = copy(
        cities = (cities + page).distinctBy(City::id),
        nextOffset = nextOffset + page.size,
        nextPage = if (page.size == PAGE_SIZE) CityNextPage.Available else CityNextPage.End,
    )
}

sealed interface CitySelectionCommand {
    data class QueryChanged(val query: String) : CitySelectionCommand
    data object RetrySearch : CitySelectionCommand
    data object LoadNextPage : CitySelectionCommand
}

data class CitySelectionUiState(
    val query: String = "",
    val results: CitySearchResults = CitySearchResults.Loading,
)

sealed interface CitySearchResults {
    data object Loading : CitySearchResults
    data class Failed(val error: CatalogResult.Error) : CitySearchResults
    data class Loaded(
        val cities: List<City> = emptyList(),
        val nextOffset: Long = 0,
        val nextPage: CityNextPage = CityNextPage.End,
    ) : CitySearchResults
}

sealed interface CityNextPage {
    data object Available : CityNextPage
    data object Loading : CityNextPage
    data object End : CityNextPage
    data class Failed(val error: CatalogResult.Error) : CityNextPage
}
