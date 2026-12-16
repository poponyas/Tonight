package com.example.tonight.feature.feed.presentation.filters

import com.example.tonight.feature.auth.domain.model.Interest
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

internal const val SEARCH_DELAY_MS = 350L

internal data class ActivityFilters(
    val date: ActivityDate = ActivityDate.All,
    val interest: Interest? = null,
    val interestCategoryId: Long? = null,
    val sort: ActivitySort = ActivitySort.Upcoming,
) {
    val narrowsResults: Boolean
        get() = date != ActivityDate.All || interest != null

    fun toQuery(
        cityId: Long,
        searchText: String,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zone),
    ): ActivityCatalogQuery {
        val days = when (date) {
            ActivityDate.All -> null
            ActivityDate.Today -> today..today
            ActivityDate.Weekend -> {
                val saturday = if (today.dayOfWeek == DayOfWeek.SUNDAY) {
                    today.minusDays(1)
                } else {
                    today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
                }
                saturday..saturday.plusDays(1)
            }
            is ActivityDate.Exact -> date.day..date.day
        }
        return ActivityCatalogQuery(
            cityId = cityId,
            search = searchText.trim().ifEmpty { null },
            interestId = interest?.id,
            sort = sort.queryValue,
            startsFrom = days?.start?.startOfDay(zone),
            startsTo = days?.endInclusive?.plusDays(1)?.startOfDay(zone),
        )
    }
}

internal sealed interface ActivityDate {
    data object All : ActivityDate
    data object Today : ActivityDate
    data object Weekend : ActivityDate
    data class Exact(val day: LocalDate) : ActivityDate
}

internal enum class ActivitySort(val queryValue: String) {
    Upcoming("starts_at"),
    Newest("created_at"),
}

private fun LocalDate.startOfDay(zone: ZoneId): String =
    atStartOfDay(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
