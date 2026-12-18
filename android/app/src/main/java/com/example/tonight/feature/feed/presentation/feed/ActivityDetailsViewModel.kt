package com.example.tonight.feature.feed.presentation.feed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityParticipant
import com.example.tonight.feature.feed.domain.model.ActivityParticipation
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.domain.usecase.CancelActivityUseCase
import com.example.tonight.feature.feed.domain.usecase.GetActivityDetailsUseCase
import com.example.tonight.feature.feed.domain.usecase.GetActivityParticipantsUseCase
import com.example.tonight.feature.feed.domain.usecase.JoinActivityUseCase
import com.example.tonight.feature.feed.domain.usecase.LeaveActivityUseCase
import com.example.tonight.feature.feed.presentation.ActivityCatalogUpdates
import com.example.tonight.navigation.ActivityDetailsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ActivityDetailsViewModel @Inject constructor(
    private val getActivityDetailsUseCase: GetActivityDetailsUseCase,
    private val getActivityParticipantsUseCase: GetActivityParticipantsUseCase,
    private val joinActivityUseCase: JoinActivityUseCase,
    private val leaveActivityUseCase: LeaveActivityUseCase,
    private val cancelActivityUseCase: CancelActivityUseCase,
    private val catalogUpdates: ActivityCatalogUpdates,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val activityId = savedStateHandle.toRoute<ActivityDetailsRoute>().activityId

    private val _uiState = MutableStateFlow<ActivityDetailsUiState>(ActivityDetailsUiState.Loading)
    val uiState: StateFlow<ActivityDetailsUiState> = _uiState.asStateFlow()

    private val _participants = MutableStateFlow(ActivityParticipantsUiState())
    val participants = _participants.asStateFlow()
    private var participantsJob: Job? = null

    init {
        loadDetails()
    }

    fun processCommand(command: ActivityDetailsCommand) {
        when (command) {
            ActivityDetailsCommand.RetryDetails -> retryDetails()
            ActivityDetailsCommand.RefreshDetails -> refreshDetails()
            is ActivityDetailsCommand.RequestCancellation -> requestCancellation(command.userId)
            ActivityDetailsCommand.DismissCancellation -> dismissCancellation()
            ActivityDetailsCommand.ExpireCancellation -> expireCancellation()
            is ActivityDetailsCommand.ConfirmCancellation -> confirmCancellation(command.userId)
            is ActivityDetailsCommand.OnParticipationClick -> onParticipationClick(command.userId)
            is ActivityDetailsCommand.ConfirmParticipationChange -> confirmParticipationChange(command.userId)
            ActivityDetailsCommand.DismissParticipationDialog -> dismissParticipationDialog()
            ActivityDetailsCommand.LoadParticipants -> loadParticipants()
        }
    }

    private fun retryDetails() {
        if (_uiState.value == ActivityDetailsUiState.Error) loadDetails()
    }

    private fun refreshDetails() {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        if (state.isBusy || state.participationDialog != null || state.showCancellationDialog) return

        viewModelScope.launch {
            reloadContent(state.copy(participationError = null, cancellationError = null))
        }
    }

    private fun requestCancellation(userId: UUID?) {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        if (state.isBusy || state.hasRefreshError) return
        if (state.statusFor(userId, Instant.now()) != ActivityDetailsStatus.Organizer) return

        _uiState.value = state.copy(showCancellationDialog = true, cancellationError = null)
    }

    private fun dismissCancellation() {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        if (state.showCancellationDialog) _uiState.value = state.copy(showCancellationDialog = false)
    }

    private fun expireCancellation() {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        if (!state.showCancellationDialog) return
        _uiState.value = state.copy(
            showCancellationDialog = false,
            cancellationError = ActivityResult.Error.ActivityStarted,
        )
    }

    private fun confirmCancellation(userId: UUID?) {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        if (!state.showCancellationDialog || state.isBusy) return
        if (userId != state.details.organizerId) {
            dismissCancellation()
            return
        }

        if (state.statusFor(userId, Instant.now()) != ActivityDetailsStatus.Organizer) {
            expireCancellation()
            return
        }

        val pending = state.copy(showCancellationDialog = false, isCancelling = true)
        _uiState.value = pending
        viewModelScope.launch {
            val result = cancelActivityUseCase(activityId)
            ensureActive()
            when (result) {
                is ActivityResult.Success -> reloadContent(
                    state = pending.copy(cancellationConfirmed = true),
                    catalogChanged = true,
                )
                is ActivityResult.Error -> reloadContent(pending.copy(cancellationError = result))
            }
        }
    }

    private fun onParticipationClick(userId: UUID?) {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        if (userId == null || state.isBusy || state.hasRefreshError || state.participationDialog != null) return

        when (state.statusFor(userId, Instant.now())) {
            ActivityDetailsStatus.Guest -> updateParticipation(state, offerWaitlist = true) {
                joinActivityUseCase(activityId, allowWaitlist = false)
            }
            ActivityDetailsStatus.Confirmed -> _uiState.value = state.copy(
                participationDialog = ActivityParticipationDialog.LeaveActivity,
            )
            ActivityDetailsStatus.Waitlisted -> _uiState.value = state.copy(
                participationDialog = ActivityParticipationDialog.LeaveWaitlist,
            )
            else -> Unit
        }
    }

    private fun confirmParticipationChange(userId: UUID?) {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        if (state.isBusy) return
        if (userId == null || !state.statusFor(userId, Instant.now()).allowsParticipation) {
            dismissParticipationDialog()
            return
        }

        when (state.participationDialog) {
            ActivityParticipationDialog.JoinWaitlist -> updateParticipation(state) {
                joinActivityUseCase(activityId, allowWaitlist = true)
            }
            ActivityParticipationDialog.LeaveActivity,
            ActivityParticipationDialog.LeaveWaitlist -> updateParticipation(state) {
                when (val result = leaveActivityUseCase(activityId)) {
                    is ActivityResult.Success -> ActivityResult.Success(null)
                    is ActivityResult.Error -> result
                }
            }
            null -> Unit
        }
    }

    private fun dismissParticipationDialog() {
        val state = _uiState.value as? ActivityDetailsUiState.Content ?: return
        _uiState.value = state.copy(participationDialog = null)
    }

    private fun updateParticipation(
        state: ActivityDetailsUiState.Content,
        offerWaitlist: Boolean = false,
        request: suspend () -> ActivityResult<ActivityParticipation?>,
    ) {
        val pending = state.copy(
            participationDialog = null,
            isUpdatingParticipation = true,
            participationError = null,
        )
        _uiState.value = pending
        viewModelScope.launch {
            val result = request()
            ensureActive()
            val ready = pending.copy(isUpdatingParticipation = false)
            when (result) {
                is ActivityResult.Success -> reloadContent(
                    state = ready.copy(details = ready.details.copy(participationState = result.data)),
                    catalogChanged = true,
                )
                is ActivityResult.Error -> {
                    val failed = ready.copy(participationError = result)
                    when (result) {
                        ActivityResult.Error.WaitlistRequired -> _uiState.value = if (offerWaitlist) {
                            ready.copy(participationDialog = ActivityParticipationDialog.JoinWaitlist)
                        } else {
                            failed
                        }
                        ActivityResult.Error.AlreadyRegistered,
                        ActivityResult.Error.ActivityStarted,
                        ActivityResult.Error.ActivityCancelled -> reloadContent(failed)
                        else -> _uiState.value = failed
                    }
                }
            }
        }
    }

    private suspend fun reloadContent(state: ActivityDetailsUiState.Content, catalogChanged: Boolean = false) {
        _uiState.value = state.copy(isRefreshing = true, hasRefreshError = false)

        if (catalogChanged) {
            catalogUpdates.notifyChanged(state.details.cityId, state.details.categoryId)
        }
        val result = getActivityDetailsUseCase(activityId)
        currentCoroutineContext().ensureActive()
        _uiState.value = when (result) {
            is ActivityResult.Success -> state.copy(
                details = result.data,
                isRefreshing = false,
                isCancelling = false,
                hasRefreshError = false,
            )
            ActivityResult.Error.NotFound -> ActivityDetailsUiState.NotFound
            is ActivityResult.Error -> state.copy(isRefreshing = false, isCancelling = false, hasRefreshError = true)
        }
        if (result is ActivityResult.Success) {
            val details = result.data
            participantsJob?.cancel()
            _participants.value = ActivityParticipantsUiState()
            if (!state.cancellationConfirmed && details.cancelledAt == null) loadParticipants()

            val catalogNeedsRefresh =
                details.availablePlaces != state.details.availablePlaces ||
                    details.cancelledAt != state.details.cancelledAt ||
                    details.participationState != state.details.participationState
            if (!catalogChanged && catalogNeedsRefresh) {
                catalogUpdates.notifyChanged(details.cityId, details.categoryId)
            }
        }
    }

    private fun loadDetails() {
        _uiState.value = ActivityDetailsUiState.Loading
        viewModelScope.launch {
            val result = getActivityDetailsUseCase(activityId)
            ensureActive()
            _uiState.value = when (result) {
                is ActivityResult.Success -> ActivityDetailsUiState.Content(result.data)
                ActivityResult.Error.NotFound -> ActivityDetailsUiState.NotFound
                is ActivityResult.Error -> ActivityDetailsUiState.Error
            }
            if (result is ActivityResult.Success && result.data.cancelledAt == null) loadParticipants()
        }
    }

    private fun loadParticipants() {
        val state = _participants.value
        val offset = state.nextOffset ?: return
        if (state.isLoading) return

        _participants.value = state.copy(isLoading = true, hasError = false)
        participantsJob = viewModelScope.launch {
            val result = getActivityParticipantsUseCase(activityId, limit = 20, offset = offset)
            ensureActive()
            _participants.value = when (result) {
                is ActivityResult.Success -> {
                    val page = result.data
                    ActivityParticipantsUiState(
                        items = (state.items + page.items).distinctBy { it.userId },
                        nextOffset = if (page.hasMore) page.offset + page.limit else null,
                    )
                }
                is ActivityResult.Error -> state.copy(isLoading = false, hasError = true)
            }
        }
    }
}

sealed interface ActivityDetailsUiState {
    data object Loading : ActivityDetailsUiState
    data object NotFound : ActivityDetailsUiState
    data object Error : ActivityDetailsUiState
    data class Content(
        val details: ActivityDetails,
        val participationDialog: ActivityParticipationDialog? = null,
        val isUpdatingParticipation: Boolean = false,
        val isRefreshing: Boolean = false,
        val hasRefreshError: Boolean = false,
        val participationError: ActivityResult.Error? = null,
        val showCancellationDialog: Boolean = false,
        val isCancelling: Boolean = false,
        val cancellationConfirmed: Boolean = false,
        val cancellationError: ActivityResult.Error? = null,
    ) : ActivityDetailsUiState {
        val isBusy: Boolean get() = isUpdatingParticipation || isRefreshing || isCancelling
    }
}

enum class ActivityParticipationDialog {
    JoinWaitlist,
    LeaveActivity,
    LeaveWaitlist,
}

data class ActivityParticipantsUiState(
    val items: List<ActivityParticipant> = emptyList(),
    val nextOffset: Int? = 0,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)

sealed interface ActivityDetailsCommand {
    data object RetryDetails : ActivityDetailsCommand
    data object RefreshDetails : ActivityDetailsCommand
    data class RequestCancellation(val userId: UUID?) : ActivityDetailsCommand
    data object DismissCancellation : ActivityDetailsCommand
    data object ExpireCancellation : ActivityDetailsCommand
    data class ConfirmCancellation(val userId: UUID?) : ActivityDetailsCommand
    data class OnParticipationClick(val userId: UUID?) : ActivityDetailsCommand
    data class ConfirmParticipationChange(val userId: UUID?) : ActivityDetailsCommand
    data object DismissParticipationDialog : ActivityDetailsCommand
    data object LoadParticipants : ActivityDetailsCommand
}
