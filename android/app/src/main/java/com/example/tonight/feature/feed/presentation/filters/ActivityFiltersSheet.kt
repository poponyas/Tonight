package com.example.tonight.feature.feed.presentation.filters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.auth.domain.model.Category
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ActivityFiltersSheet(
    applied: ActivityFilters,
    categories: List<Category>,
    fixedCategoryId: Long?,
    onDismiss: () -> Unit,
    onApply: (ActivityFilters) -> Unit,
    interestsViewModel: FilterInterestsViewModel = hiltViewModel(),
) {
    var draft by remember { mutableStateOf(applied) }
    var groupId by remember { mutableStateOf(fixedCategoryId ?: applied.interest?.categoryId) }
    var showDates by remember { mutableStateOf(false) }
    val interests by interestsViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(groupId) {
        interestsViewModel.load(groupId)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.activity_filters_title), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = {
                    draft = ActivityFilters()
                    groupId = fixedCategoryId
                }) {
                    Text(stringResource(R.string.activity_filters_reset))
                }
            }

            Text(stringResource(R.string.activity_filters_date), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(draft.date == ActivityDate.All, { draft = draft.copy(date = ActivityDate.All) }, {
                    Text(stringResource(R.string.activity_date_all))
                })
                FilterChip(draft.date == ActivityDate.Today, { draft = draft.copy(date = ActivityDate.Today) }, {
                    Text(stringResource(R.string.activity_date_today))
                })
                FilterChip(draft.date == ActivityDate.Weekend, { draft = draft.copy(date = ActivityDate.Weekend) }, {
                    Text(stringResource(R.string.activity_date_weekend))
                })
                FilterChip(draft.date is ActivityDate.Period, { showDates = true }, {
                    Text(stringResource(R.string.activity_date_period))
                })
            }
            (draft.date as? ActivityDate.Period)?.let { period ->
                val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                Text(stringResource(
                    R.string.activity_details_time_range,
                    period.first.format(formatter),
                    period.last.format(formatter),
                ))
            }

            Text(stringResource(R.string.activity_filters_interest), style = MaterialTheme.typography.titleMedium)
            if (fixedCategoryId == null) {
                val group = categories.firstOrNull { it.id == groupId }
                FilterMenu(
                    label = group?.name ?: stringResource(R.string.activity_filters_choose_group),
                    enabled = categories.isNotEmpty(),
                ) { close ->
                    categories.forEach { category ->
                        DropdownMenuItem(text = { Text(category.name) }, onClick = {
                            if (groupId != category.id) draft = draft.copy(interest = null)
                            groupId = category.id
                            close()
                        })
                    }
                }
            }
            val group = groupId
            when {
                group != null && (interests.categoryId != group || interests.isLoading) ->
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                group != null && interests.hasError -> {
                    Text(stringResource(R.string.activity_filters_interest_error))
                    TextButton(onClick = { interestsViewModel.load(group) }) {
                        Text(stringResource(R.string.feed_retry))
                    }
                }
                else -> FilterMenu(
                    label = draft.interest?.name ?: stringResource(R.string.activity_filters_any_interest),
                    enabled = group != null,
                ) { close ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.activity_filters_any_interest)) },
                        onClick = {
                            draft = draft.copy(interest = null)
                            close()
                        },
                    )
                    interests.interests.forEach { interest ->
                        DropdownMenuItem(text = { Text(interest.name) }, onClick = {
                            draft = draft.copy(interest = interest)
                            close()
                        })
                    }
                }
            }

            Text(stringResource(R.string.activity_filters_sort), style = MaterialTheme.typography.titleMedium)
            Column(Modifier.selectableGroup()) {
                ActivitySort.entries.forEach { sort ->
                    val selected = sort == draft.sort
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(selected, role = Role.RadioButton, onClick = { draft = draft.copy(sort = sort) })
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(stringResource(
                            if (sort == ActivitySort.Upcoming) R.string.activity_sort_upcoming else R.string.activity_sort_newest,
                        ))
                    }
                }
            }

            Button(onClick = { onApply(draft) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.activity_filters_apply))
            }
        }
    }

    if (showDates) {
        ActivityPeriodDialog(
            period = draft.date as? ActivityDate.Period,
            onDismiss = { showDates = false },
            onSelect = {
                draft = draft.copy(date = it)
                showDates = false
            },
        )
    }
}

@Composable
private fun FilterMenu(
    label: String,
    enabled: Boolean,
    items: @Composable (close: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(label)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items { expanded = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityPeriodDialog(
    period: ActivityDate.Period?,
    onDismiss: () -> Unit,
    onSelect: (ActivityDate.Period) -> Unit,
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = period?.first?.toPickerMillis(),
        initialSelectedEndDateMillis = period?.last?.toPickerMillis(),
    )
    val first = state.selectedStartDateMillis
    val last = state.selectedEndDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = first != null && last != null,
                onClick = {
                    if (first != null && last != null) {
                        onSelect(ActivityDate.Period(first.toPickerDate(), last.toPickerDate()))
                    }
                },
            ) {
                Text(stringResource(R.string.activity_date_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.activity_date_cancel)) }
        },
    ) {
        DateRangePicker(state = state, modifier = Modifier.heightIn(max = 480.dp))
    }
}

private fun LocalDate.toPickerMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toPickerDate(): LocalDate =
    Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()
