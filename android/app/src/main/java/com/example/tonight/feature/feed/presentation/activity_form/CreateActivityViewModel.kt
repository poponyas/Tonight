package com.example.tonight.feature.feed.presentation.activity_form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import com.example.tonight.feature.catalog.domain.usecase.GetCategoriesUseCase
import com.example.tonight.feature.catalog.domain.usecase.GetCitiesUseCase
import com.example.tonight.feature.catalog.domain.usecase.GetInterestsUseCase
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.domain.usecase.CreateActivityUseCase
import com.example.tonight.feature.feed.presentation.ActivityCatalogUpdates
import com.example.tonight.feature.profile.domain.result.ProfileResult
import com.example.tonight.feature.profile.domain.usecase.GetProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class CreateActivityViewModel @Inject constructor(
    private val getProfileUseCase: GetProfileUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val getInterestsUseCase: GetInterestsUseCase,
    private val createActivityUseCase: CreateActivityUseCase,
    private val getCitiesUseCase: GetCitiesUseCase,
    private val catalogUpdates: ActivityCatalogUpdates,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActivityFormState())
    val uiState = _uiState.asStateFlow()
    private var defaultCity: City? = null

    fun hasUnsavedChanges(): Boolean = _uiState.value.draft != ActivityFormDraft(city = defaultCity)

    private var cityJob: Job? = null
    private var categoriesJob: Job? = null
    private var interestsJob: Job? = null

    init {
        loadProfileCity()
        loadCategories()
    }

    fun processCommand(command: CreateActivityCommand) {
        when (command) {
            is CreateActivityCommand.UpdateDraft -> updateDraft(command.change)
            CreateActivityCommand.LoadProfileCity -> loadProfileCity()
            CreateActivityCommand.LoadCategories -> loadCategories()
            CreateActivityCommand.RetryInterests -> retryInterests()
            CreateActivityCommand.Submit -> submit()
        }
    }

    private fun updateDraft(change: (ActivityFormDraft) -> ActivityFormDraft) {
        val state = _uiState.value
        if (state.isLocked) return

        val updated = change(state.draft)
        val categoryChanged = state.draft.category?.id != updated.category?.id
        val draft = if (categoryChanged) updated.copy(interestIds = emptySet()) else updated
        _uiState.value = state.copy(
            draft = draft,
            fieldErrors = state.fieldErrors.intersect(draft.validationErrors(Instant.now())),
            hasCityError = state.hasCityError && draft.city == null,
            submitError = null,
        )
        if (categoryChanged) loadInterests(draft.category?.id)
    }

    private fun loadProfileCity() {
        val state = _uiState.value
        if (state.isLocked || state.draft.city != null || cityJob?.isActive == true) return

        _uiState.update { it.copy(isLoadingCity = true, hasCityError = false) }
        cityJob = viewModelScope.launch {
            val result = getProfileUseCase()
            val profileCity = (result as? ProfileResult.Success)?.data?.city?.let { getCitiesUseCase.withTimeZone(it) }
            ensureActive()
            defaultCity = profileCity
            _uiState.update { current ->
                when (result) {
                    is ProfileResult.Success -> current.copy(
                        draft = current.draft.copy(city = current.draft.city ?: profileCity),
                        isLoadingCity = false,
                        fieldErrors = current.fieldErrors - ActivityFormField.City,
                    )
                    is ProfileResult.Error -> current.copy(
                        isLoadingCity = false,
                        hasCityError = current.draft.city == null,
                    )
                }
            }
        }
    }

    private fun loadCategories() {
        if (_uiState.value.isLocked || categoriesJob?.isActive == true) return

        _uiState.update { it.copy(categories = ActivityFormOptions.Loading) }
        categoriesJob = viewModelScope.launch {
            val result = getCategoriesUseCase()
            ensureActive()
            val options = when (result) {
                is CatalogResult.Success -> ActivityFormOptions.Ready(result.data.filter { it.isActive })
                is CatalogResult.Error -> ActivityFormOptions.Error
            }
            _uiState.update { it.copy(categories = options) }
        }
    }

    private fun retryInterests() {
        val state = _uiState.value
        if (!state.isLocked && state.interests == ActivityFormOptions.Error) {
            loadInterests(state.draft.category?.id)
        }
    }

    private fun loadInterests(categoryId: Long?) {
        interestsJob?.cancel()
        if (categoryId == null) {
            _uiState.update { it.copy(interests = null) }
            return
        }

        _uiState.update { it.copy(interests = ActivityFormOptions.Loading) }
        interestsJob = viewModelScope.launch {
            val result = getInterestsUseCase(categoryId)
            ensureActive()
            val options = when (result) {
                is CatalogResult.Success -> ActivityFormOptions.Ready(
                    result.data.filter { it.isActive && it.categoryId == categoryId },
                )
                is CatalogResult.Error -> ActivityFormOptions.Error
            }
            _uiState.update { it.copy(interests = options) }
        }
    }

    private fun submit() {
        val state = _uiState.value
        if (state.isLocked) return

        val errors = state.draft.validationErrors(Instant.now())
        _uiState.value = state.copy(fieldErrors = errors, submitError = null, isSaving = errors.isEmpty())
        if (errors.isNotEmpty()) return

        val activity = state.draft.toNewActivity()
        viewModelScope.launch {
            val result = createActivityUseCase(activity)
            ensureActive()
            when (result) {
                is ActivityResult.Success -> {
                    catalogUpdates.notifyChanged(activity.cityId, activity.categoryId)
                    _uiState.update { it.copy(isSaving = false, savedActivityId = result.data) }
                }
                is ActivityResult.Error -> _uiState.update { it.copy(isSaving = false, submitError = result) }
            }
        }
    }
}

sealed interface CreateActivityCommand {
    data class UpdateDraft(val change: (ActivityFormDraft) -> ActivityFormDraft) : CreateActivityCommand
    data object LoadProfileCity : CreateActivityCommand
    data object LoadCategories : CreateActivityCommand
    data object RetryInterests : CreateActivityCommand
    data object Submit : CreateActivityCommand
}
