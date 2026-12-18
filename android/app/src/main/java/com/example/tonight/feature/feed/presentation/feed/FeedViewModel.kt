package com.example.tonight.feature.feed.presentation.feed

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.model.zoneId
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import com.example.tonight.feature.catalog.domain.usecase.GetCategoriesUseCase
import com.example.tonight.feature.catalog.domain.usecase.GetCitiesUseCase
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.domain.usecase.GetActivitiesUseCase
import com.example.tonight.feature.feed.domain.usecase.GetRecommendationsUseCase
import com.example.tonight.feature.feed.presentation.ActivityCatalogUpdates
import com.example.tonight.feature.feed.presentation.filters.ActivityFilters
import com.example.tonight.feature.feed.presentation.filters.SEARCH_DELAY_MS
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.GetProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

private const val SECTION_LIMIT = 5
private const val RECOMMENDATIONS_MAX_AGE_MS = 60_000L

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val getActivitiesUseCase: GetActivitiesUseCase,
    private val getRecommendationsUseCase: GetRecommendationsUseCase,
    private val getProfileUseCase: GetProfileUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val getCitiesUseCase: GetCitiesUseCase,
    catalogUpdates: ActivityCatalogUpdates,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState = _uiState.asStateFlow()

    private var recommendationsJob: Job? = null
    private var recommendationsLoadedAt: Long? = null
    private var catalogJob: Job? = null
    private val sectionJobs = mutableMapOf<Long, Job>()
    private var categories: List<Category>? = null
    private var cityOverridden = false

    init {
        load()
        viewModelScope.launch {
            catalogUpdates.changes.collect { change ->
                recommendationsLoadedAt = null
                val state = _uiState.value
                val query = state.query ?: return@collect
                if (query.cityId != change.cityId) return@collect

                val section = state.sections.firstOrNull { it.category.id == change.categoryId }
                    ?: return@collect
                loadSection(query, section.category, cached = section.content as? FeedSectionContent.Loaded)
            }
        }
    }

    fun processCommand(command: FeedCommand) {
        when (command) {
            FeedCommand.RefreshRecommendationsIfStale -> refreshRecommendationsIfStale()
            FeedCommand.LoadRecommendations -> loadRecommendations()
            is FeedCommand.SelectCity -> selectCity(command.city)
            is FeedCommand.OnProfileCityChanged -> onProfileCityChanged(command.city)
            is FeedCommand.ChangeSearch -> changeSearch(command.text)
            is FeedCommand.ApplyFilters -> applyFilters(command.filters)
            FeedCommand.Retry -> retry()
            is FeedCommand.RetrySection -> retrySection(command.categoryId)
        }
    }

    private fun refreshRecommendationsIfStale() {
        val loadedAt = recommendationsLoadedAt
        if (loadedAt == null || SystemClock.elapsedRealtime() - loadedAt >= RECOMMENDATIONS_MAX_AGE_MS) {
            loadRecommendations()
        }
    }

    private fun loadRecommendations() {
        if (!_uiState.value.showRecommendations || recommendationsJob?.isActive == true) return
        _uiState.update { it.copy(recommendations = FeedSectionContent.Loading) }
        recommendationsJob = viewModelScope.launch {
            val result = getRecommendationsUseCase()
            ensureActive()
            val content = when (result) {
                is ActivityResult.Success -> {
                    recommendationsLoadedAt = SystemClock.elapsedRealtime()
                    FeedSectionContent.Loaded(result.data)
                }
                is ActivityResult.Error -> FeedSectionContent.Error
            }
            _uiState.update { it.copy(recommendations = content) }
        }
    }

    private fun selectCity(city: City) {
        if (city.id == _uiState.value.city?.id) return
        cityOverridden = true
        load(city)
    }

    private fun onProfileCityChanged(city: City) {
        if (!cityOverridden && city.id != _uiState.value.city?.id) load(city)
    }

    private fun changeSearch(text: String) {
        val state = _uiState.value
        _uiState.value = state.copy(searchText = text)
        if (state.searchText.trim() != text.trim()) load(state.city, debounce = true)
        if (text.isBlank()) refreshRecommendationsIfStale()
    }

    private fun applyFilters(filters: ActivityFilters) {
        val state = _uiState.value
        _uiState.value = state.copy(filters = filters)
        if (_uiState.value.showRecommendations) refreshRecommendationsIfStale()
        load(state.city)
    }

    private fun retry() {
        val state = _uiState.value
        if (state.hasLoadError) load(state.city)
    }

    private fun retrySection(categoryId: Long) {
        val state = _uiState.value
        val query = state.query ?: return
        val section = state.sections.firstOrNull { it.category.id == categoryId } ?: return
        when (val content = section.content) {
            FeedSectionContent.Error -> loadSection(query, section.category)
            is FeedSectionContent.Loaded -> if (content.refreshFailed) loadSection(query, section.category, cached = content)
            FeedSectionContent.Loading -> Unit
        }
    }

    private fun load(selectedCity: City? = null, debounce: Boolean = false) {
        catalogJob?.cancel()
        sectionJobs.values.forEach { it.cancel() }
        sectionJobs.clear()
        _uiState.update {
            it.copy(
                city = selectedCity,
                query = null,
                isLoading = true,
                hasCatalogError = false,
                previousSections = if (debounce) it.previousSections.ifEmpty {
                    it.sections.filter { section ->
                        val content = section.content as? FeedSectionContent.Loaded
                        content != null && content.activities.isNotEmpty()
                    }
                } else emptyList(),
                sections = emptyList(),
            )
        }

        catalogJob = viewModelScope.launch {
            if (debounce) delay(SEARCH_DELAY_MS.milliseconds)
            val city = selectedCity?.let { getCitiesUseCase.withTimeZone(it) } ?: when (val result = getProfileUseCase()) {
                is ProfileResult.Success -> getCitiesUseCase.withTimeZone(result.data.city)
                is ProfileResult.Error -> {
                    ensureActive()
                    _uiState.update { it.copy(isLoading = false, hasCatalogError = true, previousSections = emptyList()) }
                    return@launch
                }
            }
            ensureActive()
            _uiState.update { it.copy(city = city) }

            val activeCategories = categories ?: when (val result = getCategoriesUseCase()) {
                is CatalogResult.Success -> result.data.filter { it.isActive }
                is CatalogResult.Error -> {
                    ensureActive()
                    _uiState.update { it.copy(isLoading = false, hasCatalogError = true, previousSections = emptyList()) }
                    return@launch
                }
            }
            ensureActive()
            categories = activeCategories
            val state = _uiState.value
            val query = state.filters.toQuery(city.id, state.searchText, zone = city.zoneId())
            val interestCategoryId = state.filters.interest?.categoryId
            val sections =
                activeCategories.filter { interestCategoryId == null || it.id == interestCategoryId }
            _uiState.value = state.copy(
                isLoading = false,
                query = query,
                filterCategories = activeCategories,
                previousSections = if (sections.isEmpty()) emptyList() else state.previousSections,
                sections = sections.map { FeedSection(it, FeedSectionContent.Loading) },
            )
            sections.forEach { loadSection(query, it) }
        }
    }

    private fun loadSection(query: ActivityCatalogQuery, category: Category, cached: FeedSectionContent.Loaded? = null) {
        sectionJobs[category.id]?.cancel()
        updateSection(category.id, cached?.copy(refreshFailed = false) ?: FeedSectionContent.Loading)
        sectionJobs[category.id] = viewModelScope.launch {
            val result = getActivitiesUseCase(
                query = query,
                categoryId = category.id,
                limit = SECTION_LIMIT,
                offset = 0,
            )
            ensureActive()
            val content = when (result) {
                is ActivityResult.Success -> FeedSectionContent.Loaded(result.data.items)
                is ActivityResult.Error -> cached?.copy(refreshFailed = true) ?: FeedSectionContent.Error
            }
            updateSection(category.id, content)
        }
    }

    private fun updateSection(categoryId: Long, content: FeedSectionContent) {
        _uiState.update { state ->
            val updated = state.sections.map { section ->
                if (section.category.id == categoryId) section.copy(content = content) else section
            }
            state.copy(
                sections = updated,
                previousSections = if (updated.any { it.content == FeedSectionContent.Loading }) {
                    state.previousSections
                } else emptyList(),
            )
        }
    }
}

data class FeedUiState(
    val recommendations: FeedSectionContent = FeedSectionContent.Loading,
    val city: City? = null,
    val isLoading: Boolean = true,
    val hasCatalogError: Boolean = false,
    val previousSections: List<FeedSection> = emptyList(),
    val sections: List<FeedSection> = emptyList(),
    val searchText: String = "",
    val filters: ActivityFilters = ActivityFilters(),
    val query: ActivityCatalogQuery? = null,
    val filterCategories: List<Category> = emptyList(),
) {
    val showRecommendations: Boolean get() = searchText.isBlank() && filters == ActivityFilters()
    val hasLoadError: Boolean get() = hasCatalogError ||
        (sections.isNotEmpty() && sections.all { it.content == FeedSectionContent.Error })
}

data class FeedSection(val category: Category, val content: FeedSectionContent)

sealed interface FeedSectionContent {
    data object Loading : FeedSectionContent
    data object Error : FeedSectionContent
    data class Loaded(val activities: List<ActivityListItem>, val refreshFailed: Boolean = false) : FeedSectionContent
}

sealed interface FeedCommand {
    data object RefreshRecommendationsIfStale : FeedCommand
    data object LoadRecommendations : FeedCommand
    data class SelectCity(val city: City) : FeedCommand
    data class OnProfileCityChanged(val city: City) : FeedCommand
    data class ChangeSearch(val text: String) : FeedCommand
    data class ApplyFilters(val filters: ActivityFilters) : FeedCommand
    data object Retry : FeedCommand
    data class RetrySection(val categoryId: Long) : FeedCommand
}
