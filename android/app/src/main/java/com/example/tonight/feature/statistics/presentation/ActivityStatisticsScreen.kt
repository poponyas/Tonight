package com.example.tonight.feature.statistics.presentation

import com.example.tonight.ui.components.ScreenTitle
import com.example.tonight.ui.components.ScreenBackButton
import android.app.DatePickerDialog
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.statistics.domain.model.AppStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatisticsItem
import com.example.tonight.feature.statistics.domain.model.PersonalStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import com.example.tonight.feature.statistics.domain.model.WaitlistStatistics
import java.util.Locale
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class PeriodBoundary { From, Through }

@Composable
internal fun ActivityStatisticsScreen(
    state: ActivityStatisticsUiState,
    onBack: () -> Unit,
    onSection: (StatisticsSection) -> Unit,
    onMonth: (Long) -> Unit,
    onPeriod: (StatisticsPeriod) -> Unit,
    onSelectCity: () -> Unit,
    onClearCity: () -> Unit,
    onRetry: () -> Unit,
) {
    val locale = Locale.forLanguageTag("ru-RU")
    val monthLabel = state.month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("dd.MM.yyyy", locale) }
    val count = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val percent = remember(locale) { NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 2 } }
    val decimal = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 } }
    val colors = MaterialTheme.colorScheme
    val tabColors = FilterChipDefaults.filterChipColors(
        containerColor = colors.surface,
        labelColor = colors.onSurface,
        selectedContainerColor = colors.primary.copy(alpha = 0.16f),
        selectedLabelColor = colors.onSurface,
    )
    var editing by rememberSaveable { mutableStateOf<PeriodBoundary?>(null) }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreenBackButton(onBack = onBack, modifier = Modifier.align(Alignment.Top))
                ScreenTitle(
                    text = stringResource(if (state.admin) R.string.statistics_admin_title else R.string.statistics_title),
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (section in state.sections) {
                    val selected = state.section == section
                    FilterChip(
                        selected = selected,
                        onClick = { onSection(section) },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(section.label), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        colors = tabColors,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) colors.primary.copy(alpha = 0.24f) else colors.outlineVariant,
                        ),
                    )
                }
            }
            if (state.section == StatisticsSection.Personal) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onMonth(-1) }, enabled = state.month.year > 1 || state.month.monthValue > 1) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.statistics_previous_month))
                    }
                    Text(monthLabel, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { onMonth(1) }, enabled = state.month.year < 9999 || state.month.monthValue < 12) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.statistics_next_month))
                    }
                }
            } else {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatisticsDateButton(
                            label = stringResource(R.string.statistics_from, state.period.from.format(dateFormatter)),
                            modifier = Modifier.weight(1f),
                            onClick = { editing = PeriodBoundary.From },
                        )
                        StatisticsDateButton(
                            label = stringResource(R.string.statistics_through, state.period.through.format(dateFormatter)),
                            modifier = Modifier.weight(1f),
                            onClick = { editing = PeriodBoundary.Through },
                        )
                    }
                    if (state.section != StatisticsSection.Summary) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = onSelectCity, modifier = Modifier.weight(1f)) {
                                Text(state.cityName ?: stringResource(R.string.statistics_all_cities))
                            }
                            if (state.cityId != null) {
                                TextButton(onClick = onClearCity) { Text(stringResource(R.string.statistics_all_cities)) }
                            }
                        }
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (val result = state.result) {
                    null -> CircularProgressIndicator()
                    is ActivityResult.Error -> StatisticsMessage(
                        message = when (result) {
                            ActivityResult.Error.Connection -> R.string.statistics_connection_error
                            ActivityResult.Error.Unauthorized -> R.string.statistics_unauthorized
                            ActivityResult.Error.ActivityForbidden -> R.string.statistics_forbidden
                            else -> R.string.statistics_load_error
                        },
                        onRetry = onRetry,
                    )
                    is ActivityResult.Success -> when (val report = result.data) {
                        is PersonalStatistics -> PersonalStatisticsContent(report, count)
                        is AppStatistics -> AppStatisticsContent(report, count)
                        is WaitlistStatistics -> WaitlistStatisticsContent(report, dateFormatter, count, percent, decimal)
                        is CategoryStatistics -> if (report.items.isEmpty()) {
                            StatisticsMessage(R.string.statistics_categories_empty)
                        } else {
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(report.items, key = { "${it.cityId}/${it.categoryId}" }) { item ->
                                    CategoryStatisticsCard(item, count, percent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { boundary ->
        val from = boundary == PeriodBoundary.From
        StatisticsDatePicker(
            title = if (from) R.string.statistics_pick_start else R.string.statistics_pick_end,
            initial = if (from) state.period.from else state.period.through,
            min = state.period.from.takeUnless { from },
            max = state.period.through.takeIf { from },
            onDismiss = { editing = null },
            onSelected = { date ->
                editing = null
                onPeriod(if (from) state.period.copy(from = date) else state.period.copy(through = date))
            },
        )
    }
}

@Composable
private fun StatisticsDateButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PersonalStatisticsContent(report: PersonalStatistics, count: NumberFormat) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StatisticsValues {
                StatisticsValue(R.string.statistics_completed, count.format(report.completedCount))
                StatisticsValue(R.string.statistics_cancelled, count.format(report.cancelledCount))
                StatisticsValue(R.string.statistics_not_admitted, count.format(report.notAdmittedCount))
            }
        }
        if (report.isEmpty) {
            item { StatisticsMessage(R.string.statistics_personal_empty) }
        }
    }
}

@Composable
private fun AppStatisticsContent(report: AppStatistics, count: NumberFormat) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StatisticsValues {
                Text(stringResource(R.string.statistics_admin_accounts), style = MaterialTheme.typography.titleMedium)
                StatisticsValue(R.string.statistics_admin_new_accounts, count.format(report.newUsersCount))
                StatisticsValue(R.string.statistics_admin_deleted_accounts, count.format(report.deletedUsersCount))
            }
        }
        item {
            StatisticsValues {
                Text(stringResource(R.string.statistics_admin_created_activities), style = MaterialTheme.typography.titleMedium)
                StatisticsValue(R.string.statistics_admin_created_total, count.format(report.createdActivitiesCount))
                StatisticsValue(R.string.statistics_admin_planned, count.format(report.plannedCount))
                StatisticsValue(R.string.statistics_admin_ongoing, count.format(report.ongoingCount))
                StatisticsValue(R.string.statistics_admin_completed, count.format(report.completedCount))
                StatisticsValue(R.string.statistics_admin_cancelled, count.format(report.cancelledCount))
            }
        }
    }
}

@Composable
private fun WaitlistStatisticsContent(
    report: WaitlistStatistics,
    dateFormatter: DateTimeFormatter,
    count: NumberFormat,
    percent: NumberFormat,
    decimal: NumberFormat,
) {
    val unavailable = stringResource(R.string.statistics_admin_no_value)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (report.weeks.isEmpty()) {
            item { StatisticsMessage(R.string.statistics_admin_waitlist_empty) }
        }
        items(report.weeks, key = { it.weekStart.toString() }) { week ->
            StatisticsValues {
                Text(
                    text = stringResource(R.string.statistics_admin_week, week.weekStart.format(dateFormatter)),
                    style = MaterialTheme.typography.titleMedium,
                )
                StatisticsValue(R.string.statistics_admin_waitlisted, count.format(week.waitlistedCount))
                StatisticsValue(R.string.statistics_admin_promoted, count.format(week.promotedCount))
                StatisticsValue(R.string.statistics_admin_cancelled_waiting, count.format(week.cancelledBeforeConfirmationCount))
                StatisticsValue(R.string.statistics_admin_still_waiting, count.format(week.stillWaitingCount))
                StatisticsValue(R.string.statistics_admin_conversion, week.conversionPercent?.let { percent.format(it / 100) } ?: unavailable)
                StatisticsValue(R.string.statistics_admin_avg_wait, week.avgWaitSeconds?.let(decimal::format) ?: unavailable)
                StatisticsValue(
                    R.string.statistics_admin_conversion_change,
                    week.conversionChangePp?.let { if (it > 0) "+${decimal.format(it)}" else decimal.format(it) } ?: unavailable,
                )
            }
        }
    }
}

@Composable
private fun CategoryStatisticsCard(item: CategoryStatisticsItem, count: NumberFormat, percent: NumberFormat) {
    StatisticsValues {
        Text(item.categoryName, style = MaterialTheme.typography.titleMedium)
        Text(item.cityName, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatisticsValue(R.string.statistics_rank, count.format(item.rank))
        StatisticsValue(R.string.statistics_activities, count.format(item.activitiesCount))
        StatisticsValue(R.string.statistics_capacity, count.format(item.totalCapacity))
        StatisticsValue(R.string.statistics_confirmed, count.format(item.confirmedCount))
        StatisticsValue(R.string.statistics_waitlisted, count.format(item.waitlistedCount))
        StatisticsValue(R.string.statistics_occupancy, percent.format(item.occupancyPercent / 100))
    }
}

@Composable
private fun StatisticsValues(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun StatisticsValue(@StringRes label: Int, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StatisticsMessage(@StringRes message: Int, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(message), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.feed_retry)) }
        }
    }
}

@Composable
private fun StatisticsDatePicker(
    @StringRes title: Int,
    initial: LocalDate,
    min: LocalDate?,
    max: LocalDate?,
    onDismiss: () -> Unit,
    onSelected: (LocalDate) -> Unit,
) {
    val baseContext = LocalContext.current
    val currentConfiguration = LocalConfiguration.current
    val context = remember(baseContext, currentConfiguration) {
        val configuration = Configuration(currentConfiguration)
        configuration.setLocale(Locale.forLanguageTag("ru-RU"))
        ContextThemeWrapper(baseContext, baseContext.theme).apply {
            applyOverrideConfiguration(configuration)
        }
    }
    val dismiss by rememberUpdatedState(onDismiss)
    val select by rememberUpdatedState(onSelected)

    DisposableEffect(context, title, initial, min, max) {
        val zone = ZoneId.systemDefault()
        val dialog = DatePickerDialog(
            context,
            { _, year, month, day -> select(LocalDate.of(year, month + 1, day)) },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth,
        )
        min?.let { dialog.datePicker.minDate = it.atStartOfDay(zone).toInstant().toEpochMilli() }
        max?.let { dialog.datePicker.maxDate = it.atStartOfDay(zone).toInstant().toEpochMilli() }
        dialog.setTitle(title)
        dialog.setOnCancelListener { dismiss() }
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}
