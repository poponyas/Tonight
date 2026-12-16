package com.example.tonight.feature.statistics.domain.model

import java.time.LocalDate

internal sealed interface ActivityStatistics

internal data class PersonalStatistics(
    val completedCount: Long,
    val cancelledCount: Long,
    val notAdmittedCount: Long,
) : ActivityStatistics {
    val isEmpty: Boolean
        get() = completedCount == 0L && cancelledCount == 0L && notAdmittedCount == 0L
}

internal data class CategoryStatistics(val items: List<CategoryStatisticsItem>) : ActivityStatistics

internal data class CategoryStatisticsItem(
    val cityId: Long,
    val cityName: String,
    val categoryId: Long,
    val categoryName: String,
    val activitiesCount: Long,
    val totalCapacity: Long,
    val confirmedCount: Long,
    val waitlistedCount: Long,
    val occupancyPercent: Double,
    val rank: Long,
)

internal data class StatisticsPeriod(val from: LocalDate, val through: LocalDate) {
    val until: LocalDate
        get() = through.plusDays(1)
}
