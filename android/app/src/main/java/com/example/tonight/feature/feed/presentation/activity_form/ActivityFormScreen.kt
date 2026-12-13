package com.example.tonight.feature.feed.presentation.activity_form

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.model.Category
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.feed.presentation.feed.activityStartLabel
import java.time.OffsetDateTime

@Composable
internal fun ActivityFormScreen(
    @StringRes title: Int,
    @StringRes submitLabel: Int,
    state: ActivityFormState,
    onDraftChange: ((ActivityFormDraft) -> ActivityFormDraft) -> Unit,
    onSelectCity: () -> Unit,
    onRetryCity: () -> Unit,
    onRetryCategories: () -> Unit,
    onRetryInterests: () -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    val draft = state.draft
    val enabled = !state.isLocked
    val focus = LocalFocusManager.current
    var dateField by rememberSaveable { mutableStateOf<ActivityFormField?>(null) }
    var invalidLocalTime by rememberSaveable { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, enabled = enabled) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBackIos, stringResource(R.string.auth_code_back))
                }
                Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ActivityInput(
                    label = R.string.activity_form_title,
                    value = draft.title,
                    onValueChange = { value -> onDraftChange { it.copy(title = value) } },
                    enabled = enabled,
                    error = R.string.activity_form_title_error.takeIf { ActivityFormField.Title in state.fieldErrors },
                )
                ActivityCategoryField(
                    options = state.categories,
                    selected = draft.category,
                    enabled = enabled,
                    hasError = ActivityFormField.Category in state.fieldErrors,
                    onSelect = { category -> onDraftChange { it.copy(category = category) } },
                    onRetry = onRetryCategories,
                )
                Column {
                    ActivityFormChoice(
                        label = R.string.activity_form_city,
                        value = draft.city?.name ?: stringResource(
                            if (state.isLoadingCity) R.string.activity_form_city_loading else R.string.activity_form_city_choose,
                        ),
                        enabled = enabled,
                        onClick = {
                            focus.clearFocus()
                            onSelectCity()
                        },
                    )
                    if (state.hasCityError) {
                        ActivityFormRetry(R.string.activity_form_city_load_error, enabled, onRetryCity)
                    }
                    if (ActivityFormField.City in state.fieldErrors) {
                        ActivityFormError(R.string.activity_form_city_error)
                    }
                }
                ActivityInput(
                    label = R.string.activity_form_location,
                    value = draft.locationText,
                    onValueChange = { value -> onDraftChange { it.copy(locationText = value) } },
                    enabled = enabled,
                    error = R.string.activity_form_location_error.takeIf { ActivityFormField.Location in state.fieldErrors },
                )
                Column {
                    ActivityFormChoice(
                        label = R.string.activity_form_start,
                        value = draft.startsAt?.let { activityStartLabel(it) }
                            ?: stringResource(R.string.activity_form_choose_date_time),
                        enabled = enabled,
                        onClick = {
                            focus.clearFocus()
                            invalidLocalTime = false
                            dateField = ActivityFormField.StartsAt
                        },
                    )
                    if (ActivityFormField.StartsAt in state.fieldErrors) {
                        ActivityFormError(R.string.activity_form_start_error)
                    }
                }
                Column {
                    ActivityFormChoice(
                        label = R.string.activity_form_end,
                        value = draft.endsAt?.let { activityStartLabel(it) }
                            ?: stringResource(R.string.activity_form_default_end),
                        enabled = enabled,
                        onClick = {
                            focus.clearFocus()
                            invalidLocalTime = false
                            dateField = ActivityFormField.EndsAt
                        },
                    )
                    if (ActivityFormField.EndsAt in state.fieldErrors) {
                        ActivityFormError(R.string.activity_form_end_error)
                    }
                    if (draft.endsAt != null) {
                        TextButton(onClick = { onDraftChange { it.copy(endsAt = null) } }, enabled = enabled) {
                            Text(stringResource(R.string.activity_form_reset_end))
                        }
                    }
                }
                if (invalidLocalTime) ActivityFormError(R.string.activity_form_invalid_local_time)
                ActivityInput(
                    label = R.string.activity_form_capacity,
                    value = draft.capacity,
                    onValueChange = { value -> onDraftChange { it.copy(capacity = value) } },
                    enabled = enabled,
                    error = R.string.activity_form_capacity_error.takeIf { ActivityFormField.Capacity in state.fieldErrors },
                    hint = R.string.activity_form_capacity_hint,
                    keyboardType = KeyboardType.Number,
                )
                ActivityInterestFields(state, enabled, onDraftChange, onRetryInterests)
                ActivityInput(
                    label = R.string.activity_form_description_optional,
                    value = draft.description,
                    onValueChange = { value -> onDraftChange { it.copy(description = value) } },
                    enabled = enabled,
                    error = R.string.activity_form_description_error.takeIf { ActivityFormField.Description in state.fieldErrors },
                    singleLine = false,
                )
            }

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (state.fieldErrors.isNotEmpty()) ActivityFormError(R.string.activity_form_fields_error)
                state.submitError?.let { ActivityFormError(activityFormErrorMessage(it)) }
                Button(
                    onClick = {
                        focus.clearFocus()
                        onSubmit()
                    },
                    enabled = enabled && !invalidLocalTime,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(submitLabel))
                    }
                }
            }
        }
    }

    dateField?.let { field ->
        val isStart = field == ActivityFormField.StartsAt
        val initial = remember(field) {
            if (isStart) {
                draft.startsAt ?: OffsetDateTime.now().plusHours(1)
            } else {
                draft.endsAt ?: (draft.startsAt ?: OffsetDateTime.now().plusHours(1)).plusHours(2)
            }
        }
        ActivityDateTimePicker(
            title = if (isStart) R.string.activity_form_start else R.string.activity_form_end,
            initial = initial,
            onDismiss = { dateField = null },
            onSelected = { selected ->
                invalidLocalTime = selected == null
                if (selected != null) {
                    onDraftChange {
                        if (isStart) it.copy(startsAt = selected) else it.copy(endsAt = selected)
                    }
                }
                dateField = null
            },
        )
    }
}

@Composable
private fun ActivityInput(
    @StringRes label: Int,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    @StringRes error: Int?,
    @StringRes hint: Int? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    val message = error ?: hint
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(stringResource(label)) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        maxLines = if (singleLine) 1 else 6,
        isError = error != null,
        supportingText = if (message == null) null else {
            { Text(stringResource(message)) }
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            keyboardType = keyboardType,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
    )
}

@Composable
private fun ActivityCategoryField(
    options: ActivityFormOptions<Category>,
    selected: Category?,
    enabled: Boolean,
    hasError: Boolean,
    onSelect: (Category) -> Unit,
    onRetry: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val categories = (options as? ActivityFormOptions.Ready)?.items.orEmpty()
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        Box {
            ActivityFormChoice(
                label = R.string.activity_form_category,
                value = selected?.name ?: stringResource(
                    if (options == ActivityFormOptions.Loading) R.string.activity_form_categories_loading
                    else R.string.activity_form_category_choose,
                ),
                enabled = enabled && categories.isNotEmpty(),
                onClick = {
                    focus.clearFocus()
                    expanded = true
                },
            )
            DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
                categories.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(category.name) },
                        onClick = {
                            expanded = false
                            onSelect(category)
                        },
                    )
                }
            }
        }
        if (options == ActivityFormOptions.Error) {
            ActivityFormRetry(R.string.activity_form_categories_error, enabled, onRetry)
        } else if (options is ActivityFormOptions.Ready && categories.isEmpty()) {
            ActivityFormRetry(R.string.activity_form_categories_empty, enabled, onRetry)
        }
        if (hasError) ActivityFormError(R.string.activity_form_category_error)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivityInterestFields(
    state: ActivityFormState,
    enabled: Boolean,
    onDraftChange: ((ActivityFormDraft) -> ActivityFormDraft) -> Unit,
    onRetry: () -> Unit,
) {
    val options = state.interests ?: return
    if (options is ActivityFormOptions.Ready && options.items.isEmpty()) return
    Column {
        Text(stringResource(R.string.activity_form_interests_optional), style = MaterialTheme.typography.titleSmall)
        when (options) {
            ActivityFormOptions.Loading -> CircularProgressIndicator(modifier = Modifier.size(20.dp))
            ActivityFormOptions.Error -> ActivityFormRetry(R.string.activity_form_interests_error, enabled, onRetry)
            is ActivityFormOptions.Ready -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.items.forEach { interest ->
                    FilterChip(
                        selected = interest.id in state.draft.interestIds,
                        enabled = enabled,
                        onClick = {
                            onDraftChange { draft ->
                                if (draft.category?.id != interest.categoryId) {
                                    draft
                                } else {
                                    val ids = draft.interestIds
                                    draft.copy(interestIds = if (interest.id in ids) ids - interest.id else ids + interest.id)
                                }
                            }
                        },
                        label = { Text(interest.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityFormChoice(@StringRes label: Int, value: String, enabled: Boolean, onClick: () -> Unit) {
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(value, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ActivityFormRetry(@StringRes message: Int, enabled: Boolean, onRetry: () -> Unit) {
    ActivityFormError(message)
    TextButton(onClick = onRetry, enabled = enabled) { Text(stringResource(R.string.feed_retry)) }
}

@Composable
private fun ActivityFormError(@StringRes message: Int) {
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}

@StringRes
private fun activityFormErrorMessage(error: ActivityResult.Error): Int = when (error) {
    ActivityResult.Error.ScheduleConflict -> R.string.activity_participation_schedule_conflict
    ActivityResult.Error.InvalidCategory -> R.string.activity_form_category_unavailable
    ActivityResult.Error.InvalidCity -> R.string.activity_form_city_unavailable
    ActivityResult.Error.InvalidInterests -> R.string.activity_form_interests_unavailable
    ActivityResult.Error.InvalidStartsAt -> R.string.activity_form_start_error
    ActivityResult.Error.InvalidEndsAt -> R.string.activity_form_end_error
    ActivityResult.Error.InvalidInput, ActivityResult.Error.InvalidRequest -> R.string.activity_form_fields_error
    ActivityResult.Error.Connection, ActivityResult.Error.InvalidResponse, ActivityResult.Error.Server ->
        R.string.activity_form_check_saved
    else -> R.string.activity_form_submit_error
}
