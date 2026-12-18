package com.example.tonight.feature.feed.presentation.filters

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.catalog.domain.model.Category
import com.example.tonight.ui.components.SystemDatePicker
import com.example.tonight.ui.theme.BorderColor
import com.example.tonight.ui.theme.FieldBackground
import com.example.tonight.ui.theme.PrimaryText
import com.example.tonight.ui.theme.ScreenBackground
import com.example.tonight.ui.theme.SelectedOrange
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActivityFiltersSheet(
    applied: ActivityFilters,
    categories: List<Category>,
    fixedCategoryId: Long?,
    onDismiss: () -> Unit,
    onApply: (ActivityFilters) -> Unit,
    interestsViewModel: FilterInterestsViewModel = hiltViewModel(),
) {
    var draft by remember { mutableStateOf(applied) }
    var groupId by remember { mutableStateOf(fixedCategoryId ?: applied.interestCategoryId ?: applied.interest?.categoryId) }
    val exactDay = (draft.date as? ActivityDate.Exact)?.day
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    if (pickingDate) {
        SystemDatePicker(
            title = R.string.activity_filters_date,
            initial = exactDay ?: LocalDate.now(),
            min = null,
            max = null,
            onDismiss = { pickingDate = false },
            onSelected = {
                draft = draft.copy(date = ActivityDate.Exact(it))
                pickingDate = false
            },
        )
    }
    val interests by interestsViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(groupId) {
        interestsViewModel.processCommand(FilterInterestsCommand.Load(groupId))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ScreenBackground,
        contentColor = PrimaryText,
        tonalElevation = 0.dp,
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

            Text(stringResource(R.string.activity_filters_date), style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DateChip(stringResource(R.string.activity_date_all), draft.date == ActivityDate.All) {
                    draft = draft.copy(date = ActivityDate.All)
                }
                DateChip(stringResource(R.string.activity_date_today), draft.date == ActivityDate.Today) {
                    draft = draft.copy(date = ActivityDate.Today)
                }
                DateChip(stringResource(R.string.activity_date_weekend), draft.date == ActivityDate.Weekend) {
                    draft = draft.copy(date = ActivityDate.Weekend)
                }
                val formatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy") }
                DateChip(exactDay?.format(formatter) ?: stringResource(R.string.activity_date_specific), exactDay != null) {
                    pickingDate = true
                }
            }

            Text(stringResource(R.string.activity_filters_interest), style = MaterialTheme.typography.titleLarge)
            if (fixedCategoryId == null) {
                val group = categories.firstOrNull { it.id == groupId }
                FilterMenu(
                    label = group?.name ?: stringResource(R.string.activity_filters_choose_group),
                    enabled = categories.isNotEmpty(),
                ) { close ->
                    categories.forEach { category ->
                        DropdownMenuItem(text = { Text(category.name, style = MaterialTheme.typography.bodyLarge) }, onClick = {
                            if (groupId != category.id) draft = draft.copy(interest = null, interestCategoryId = category.id)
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
                    Text(stringResource(R.string.activity_filters_interest_error), modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    TextButton(onClick = { interestsViewModel.processCommand(FilterInterestsCommand.Load(group)) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(R.string.feed_retry))
                    }
                }
                else -> FilterMenu(
                    label = draft.interest?.name ?: stringResource(R.string.activity_filters_any_interest),
                    enabled = group != null,
                ) { close ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.activity_filters_any_interest), style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            draft = draft.copy(interest = null)
                            close()
                        },
                    )
                    interests.interests.forEach { interest ->
                        DropdownMenuItem(text = { Text(interest.name, style = MaterialTheme.typography.bodyLarge) }, onClick = {
                            draft = draft.copy(interest = interest)
                            close()
                        })
                    }
                }
            }

            Text(stringResource(R.string.activity_filters_sort), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.selectableGroup()) {
                ActivitySort.entries.forEach { sort ->
                    val selected = sort == draft.sort
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(selected, role = Role.RadioButton, onClick = { draft = draft.copy(sort = sort) })
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(stringResource(
                            if (sort == ActivitySort.Upcoming) R.string.activity_sort_upcoming else R.string.activity_sort_newest,
                        ), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            Button(
                onClick = { onApply(draft.copy(interestCategoryId = groupId)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(contentColor = PrimaryText),
            ) {
                Text(stringResource(R.string.activity_filters_apply), style = MaterialTheme.typography.labelLarge)
            }
        }
    }

}

@Composable
private fun FilterMenu(
    label: String,
    enabled: Boolean,
    items: @Composable (close: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = !expanded },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = FieldBackground, contentColor = MaterialTheme.colorScheme.onSurface),
            border = BorderStroke(1.dp, BorderColor),
        ) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
        }
        if (expanded && enabled) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = ScreenBackground,
                border = BorderStroke(1.dp, BorderColor),
            ) {
                Column(modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                    items { expanded = false }
                }
            }
        }
    }
}

@Composable
private fun DateChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SelectedOrange else FieldBackground,
        contentColor = PrimaryText,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}
