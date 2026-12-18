package com.example.tonight.feature.feed.presentation.activity_form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.catalog.domain.result.CatalogResult
import com.example.tonight.feature.catalog.domain.usecase.GetCitiesUseCase
import com.example.tonight.feature.catalog.domain.usecase.GetInterestsUseCase
import com.example.tonight.feature.feed.domain.model.ActivityPatch
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.domain.usecase.GetActivityDetailsUseCase
import com.example.tonight.feature.feed.domain.usecase.UpdateActivityUseCase
import com.example.tonight.feature.feed.presentation.ActivityCatalogUpdates
import com.example.tonight.navigation.EditActivityRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class EditActivityViewModel @Inject constructor(
    private val getActivityDetailsUseCase: GetActivityDetailsUseCase,
    private val getInterestsUseCase: GetInterestsUseCase,
    private val updateActivityUseCase: UpdateActivityUseCase,
    private val getCitiesUseCase: GetCitiesUseCase,
    private val catalogUpdates: ActivityCatalogUpdates,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val activityId = savedStateHandle.toRoute<EditActivityRoute>().activityId
    private val _uiState = MutableStateFlow<EditActivityUiState>(EditActivityUiState.Loading)
    val uiState = _uiState.asStateFlow()

    init {
        loadActivity()
    }

    fun processCommand(command: EditActivityCommand) {
        when (command) {
            EditActivityCommand.RetryActivity -> retryActivity()
            is EditActivityCommand.UpdateDraft -> updateDraft(command.change)
            EditActivityCommand.RetryInterests -> retryInterests()
            EditActivityCommand.Submit -> submit()
        }
    }

    private fun retryActivity() {
        if (_uiState.value is EditActivityUiState.LoadError) loadActivity()
    }

    private fun loadActivity() {
        _uiState.value = EditActivityUiState.Loading
        viewModelScope.launch {
            when (val result = getActivityDetailsUseCase(activityId)) {
                is ActivityResult.Success -> {
                    ensureActive()
                    val details = result.data
                    val baseDraft = details.toEditDraft()
                    val city = baseDraft.city?.let {
                        getCitiesUseCase.withTimeZone(it.copy(timeZone = null))
                    }
                    val draft = baseDraft.copy(city = city?.takeIf { it.timeZone != null } ?: baseDraft.city)
                    val originalInterests = details.interests.map {
                        Interest(it.id, details.categoryId, it.name, isActive = false)
                    }
                    _uiState.value = EditActivityUiState.Content(
                        originalDraft = draft,
                        originalInterests = originalInterests,
                        form = ActivityFormState(
                            draft = draft,
                            isLoadingCity = false,
                            interests = ActivityFormOptions.Loading,
                        ),
                    )
                    loadInterests(details.categoryId, originalInterests)
                }
                is ActivityResult.Error -> _uiState.value = EditActivityUiState.LoadError(result)
            }
        }
    }

    private fun updateDraft(change: (ActivityFormDraft) -> ActivityFormDraft) {
        updateContent { content ->
            val form = content.form
            if (form.isLocked) return@updateContent content
            val draft = change(form.draft).copy(category = content.originalDraft.category)
            content.copy(
                form = form.copy(
                    draft = draft,
                    fieldErrors = form.fieldErrors.intersect(draft.validationErrors(Instant.now())),
                    submitError = null,
                ),
            )
        }
    }

    private fun retryInterests() {
        val content = _uiState.value as? EditActivityUiState.Content ?: return
        val category = content.originalDraft.category ?: return
        if (!content.form.isLocked && content.form.interests == ActivityFormOptions.Error) {
            updateContent { it.copy(form = it.form.copy(interests = ActivityFormOptions.Loading)) }
            loadInterests(category.id, content.originalInterests)
        }
    }

    private fun loadInterests(categoryId: Long, originalInterests: List<Interest>) {
        viewModelScope.launch {
            val result = getInterestsUseCase(categoryId)
            ensureActive()
            val options = when (result) {
                is CatalogResult.Success -> {
                    val available = result.data.filter { it.isActive && it.categoryId == categoryId }
                    ActivityFormOptions.Ready((available + originalInterests).distinctBy { it.id })
                }
                is CatalogResult.Error -> ActivityFormOptions.Error
            }
            updateContent { it.copy(form = it.form.copy(interests = options)) }
        }
    }

    private fun submit() {
        val content = _uiState.value as? EditActivityUiState.Content ?: return
        val form = content.form
        if (form.isLocked || !content.hasUnsavedChanges) return

        val errors = form.draft.validationErrors(Instant.now())
        val patch = form.draft.changesFrom(content.originalDraft)
        if (errors.isNotEmpty() || patch == ActivityPatch()) {
            val draft = if (errors.isEmpty()) content.originalDraft else form.draft
            _uiState.value = content.copy(form = form.copy(draft = draft, fieldErrors = errors, submitError = null))
            return
        }

        _uiState.value = content.copy(form = form.copy(isSaving = true, fieldErrors = emptySet(), submitError = null))
        viewModelScope.launch {
            val result = updateActivityUseCase(activityId, patch)
            ensureActive()
            when (result) {
                is ActivityResult.Success -> {
                    val originalCityId = requireNotNull(content.originalDraft.city).id
                    val categoryId = requireNotNull(content.originalDraft.category).id
                    catalogUpdates.notifyChanged(originalCityId, categoryId)
                    patch.cityId?.let { catalogUpdates.notifyChanged(it, categoryId) }
                    updateContent { it.copy(form = it.form.copy(isSaving = false, savedActivityId = activityId)) }
                }
                is ActivityResult.Error -> updateContent {
                    it.copy(form = it.form.copy(isSaving = false, submitError = result))
                }
            }
        }
    }

    private fun updateContent(change: (EditActivityUiState.Content) -> EditActivityUiState.Content) {
        _uiState.update { if (it is EditActivityUiState.Content) change(it) else it }
    }
}

sealed interface EditActivityUiState {
    data object Loading : EditActivityUiState
    data class LoadError(val error: ActivityResult.Error) : EditActivityUiState
    data class Content(
        val originalDraft: ActivityFormDraft,
        val originalInterests: List<Interest>,
        val form: ActivityFormState,
    ) : EditActivityUiState {
        val hasUnsavedChanges: Boolean get() = form.draft != originalDraft
    }
}

sealed interface EditActivityCommand {
    data object RetryActivity : EditActivityCommand
    data class UpdateDraft(val change: (ActivityFormDraft) -> ActivityFormDraft) : EditActivityCommand
    data object RetryInterests : EditActivityCommand
    data object Submit : EditActivityCommand
}
