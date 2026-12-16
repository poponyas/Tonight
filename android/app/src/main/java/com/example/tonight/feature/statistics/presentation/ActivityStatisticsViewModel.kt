package com.example.tonight.feature.statistics.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.feature.auth.domain.model.City
import com.example.tonight.feature.feed.domain.result.ActivityResult
import com.example.tonight.feature.statistics.domain.model.ActivityStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import com.example.tonight.feature.statistics.domain.usecase.GetActivityStatisticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import javax.inject.Inject

internal enum class StatisticsSection { Personal, Categories }

internal data class ActivityStatisticsUiState(
    val section: StatisticsSection,
    val month: YearMonth,
    val period: StatisticsPeriod,
    val cityId: Long?,
    val cityName: String?,
    val result: ActivityResult<ActivityStatistics>? = null,
)

@HiltViewModel
internal class ActivityStatisticsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val getStatistics: GetActivityStatisticsUseCase,
) : ViewModel() {
    private val currentMonth = YearMonth.now(ZoneOffset.UTC)
    private val state = MutableStateFlow(
        ActivityStatisticsUiState(
            section = if (savedState.get<Boolean>("categories") == true) StatisticsSection.Categories else StatisticsSection.Personal,
            month = savedState.get<String>("month")?.let(YearMonth::parse) ?: currentMonth,
            period = StatisticsPeriod(
                from = savedState.get<String>("from")?.let(LocalDate::parse) ?: currentMonth.atDay(1),
                through = savedState.get<String>("through")?.let(LocalDate::parse) ?: currentMonth.atEndOfMonth(),
            ),
            cityId = savedState["cityId"],
            cityName = savedState["cityName"],
        ),
    )
    val uiState = state.asStateFlow()
    private var request: Job? = null

    init {
        reload(state.value)
    }

    fun selectSection(section: StatisticsSection) {
        if (section == state.value.section) return
        savedState["categories"] = section == StatisticsSection.Categories
        reload(state.value.copy(section = section))
    }

    fun changeMonth(offset: Long) {
        val month = state.value.month.plusMonths(offset)
        if (month.year !in 1..9999) return
        savedState["month"] = month.toString()
        reload(state.value.copy(month = month))
    }

    fun changePeriod(period: StatisticsPeriod) {
        if (period.from > period.through || period == state.value.period) return
        savedState["from"] = period.from.toString()
        savedState["through"] = period.through.toString()
        reload(state.value.copy(period = period))
    }

    fun selectCity(city: City?) {
        if (city?.id == state.value.cityId) return
        savedState["cityId"] = city?.id
        savedState["cityName"] = city?.name
        reload(state.value.copy(cityId = city?.id, cityName = city?.name))
    }

    fun retry() = reload(state.value)

    private fun reload(filters: ActivityStatisticsUiState) {
        request?.cancel()
        state.value = filters.copy(result = null)
        request = viewModelScope.launch {
            val result = when (filters.section) {
                StatisticsSection.Personal -> getStatistics.personal(filters.month)
                StatisticsSection.Categories -> getStatistics.categories(filters.period, filters.cityId)
            }
            ensureActive()
            state.value = filters.copy(result = result)
        }
    }
}
