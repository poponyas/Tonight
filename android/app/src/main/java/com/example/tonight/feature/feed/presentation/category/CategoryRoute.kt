package com.example.tonight.feature.feed.presentation.category

import com.example.tonight.feature.auth.domain.model.Interest
import com.example.tonight.feature.feed.domain.model.ActivityCatalogQuery
import com.example.tonight.feature.feed.presentation.filters.ActivityDate
import com.example.tonight.feature.feed.presentation.filters.ActivityFilters
import com.example.tonight.feature.feed.presentation.filters.ActivitySort
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

@Serializable
internal data class CategoryRoute(
    val categoryId: Long,
    val categoryName: String,
    val cityName: String,
    val cityId: Long,
    val search: String? = null,
    val interestId: String? = null,
    val sort: String = "starts_at",
    val startsFrom: String? = null,
    val startsTo: String? = null,
    val interestName: String? = null,
    val relativeDate: String? = null,
) {
    fun toQuery() = ActivityCatalogQuery(
        cityId = cityId,
        search = search,
        interestId = interestId?.toLong(),
        sort = sort,
        startsFrom = startsFrom,
        startsTo = startsTo,
    )

    fun toFilters() = ActivityFilters(
        date = when {
            relativeDate == "today" -> ActivityDate.Today
            relativeDate == "weekend" -> ActivityDate.Weekend
            startsFrom != null && startsTo != null -> ActivityDate.Period(
                OffsetDateTime.parse(startsFrom).toLocalDate(),
                OffsetDateTime.parse(startsTo).toLocalDate().minusDays(1),
            )
            else -> ActivityDate.All
        },
        interest = interestId?.let {
            Interest(it.toLong(), categoryId, interestName.orEmpty(), isActive = true)
        },
        sort = ActivitySort.entries.first { it.queryValue == sort },
    )
}
