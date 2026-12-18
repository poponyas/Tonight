package com.example.tonight.feature.statistics.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tonight.R
import com.example.tonight.feature.statistics.domain.model.AppStatistics
import com.example.tonight.feature.statistics.domain.model.CategoryStatisticsItem
import com.example.tonight.feature.statistics.domain.model.PersonalStatistics
import com.example.tonight.feature.statistics.domain.model.WaitlistStatistics
import java.text.NumberFormat
import java.time.format.DateTimeFormatter

@Composable
fun PersonalStatisticsContent(report: PersonalStatistics, count: NumberFormat) {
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
fun AppStatisticsContent(report: AppStatistics, count: NumberFormat) {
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
fun WaitlistStatisticsContent(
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
fun CategoryStatisticsCard(item: CategoryStatisticsItem, count: NumberFormat, percent: NumberFormat) {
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
