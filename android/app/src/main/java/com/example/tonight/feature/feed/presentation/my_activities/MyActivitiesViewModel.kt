package com.example.tonight.feature.feed.presentation.my_activities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.feed.domain.model.MyActivitiesScope
import com.example.tonight.feature.feed.domain.model.MyActivity
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.domain.usecase.GetMyActivitiesUseCase
import com.example.tonight.feature.feed.presentation.ActivityCatalogUpdates
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PAGE_SIZE = 20

@HiltViewModel
class MyActivitiesViewModel @Inject constructor(
    private val getMyActivitiesUseCase: GetMyActivitiesUseCase,
    catalogUpdates: ActivityCatalogUpdates,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyActivitiesUiState())
    val uiState = _uiState.asStateFlow()
    private var pageJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            catalogUpdates.changes.collect { load(refresh = true) }
        }
    }

    fun processCommand(command: MyActivitiesCommand) {
        when (command) {
            is MyActivitiesCommand.SelectScope -> selectScope(command.scope)
            MyActivitiesCommand.Refresh -> refresh()
            MyActivitiesCommand.LoadMore -> loadMore()
            MyActivitiesCommand.Retry -> retry()
        }
    }

    private fun selectScope(scope: MyActivitiesScope) {
        if (_uiState.value.scope == scope) return

        pageJob?.cancel()
        _uiState.value = MyActivitiesUiState(scope = scope)
        load()
    }

    private fun refresh() {
        if (!_uiState.value.isLoading) load(refresh = true)
    }

    private fun loadMore() {
        val state = _uiState.value
        if (state.items.isNotEmpty() && state.error == null) load()
    }

    private fun retry() {
        val error = _uiState.value.error ?: return
        load(refresh = error == MyActivitiesLoadError.Refresh)
    }

    private fun load(refresh: Boolean = false) {
        val state = _uiState.value
        val firstOffset = if (refresh) 0 else state.nextOffset ?: return
        if (refresh) {
            pageJob?.cancel()
        } else if (state.isLoading) {
            return
        }

        _uiState.value = state.copy(isLoading = true, isRefreshing = refresh, error = null)
        pageJob = viewModelScope.launch {
            val items = if (refresh) mutableListOf() else state.items.toMutableList()
            var offset: Int? = firstOffset
            while (offset != null) {
                val result = getMyActivitiesUseCase(state.scope, PAGE_SIZE, offset)
                ensureActive()
                when (result) {
                    is ActivityResult.Success -> {
                        items.addAll(result.data.items)
                        offset = result.data.nextOffset
                        if (!refresh || items.size >= state.items.size) break
                    }
                    is ActivityResult.Error -> {
                        _uiState.value = state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = when {
                                refresh -> MyActivitiesLoadError.Refresh
                                state.items.isEmpty() -> MyActivitiesLoadError.Initial
                                else -> MyActivitiesLoadError.More
                            },
                        )
                        return@launch
                    }
                }
            }
            _uiState.value = state.copy(
                items = items.distinctBy { it.activity.id },
                nextOffset = offset,
                isLoading = false,
                isRefreshing = false,
                error = null,
            )
        }
    }
}

data class MyActivitiesUiState(
    val scope: MyActivitiesScope = MyActivitiesScope.Confirmed,
    val items: List<MyActivity> = emptyList(),
    val nextOffset: Int? = 0,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: MyActivitiesLoadError? = null,
)

enum class MyActivitiesLoadError {
    Initial,
    More,
    Refresh,
}

sealed interface MyActivitiesCommand {
    data class SelectScope(val scope: MyActivitiesScope) : MyActivitiesCommand
    data object Refresh : MyActivitiesCommand
    data object LoadMore : MyActivitiesCommand
    data object Retry : MyActivitiesCommand
}
