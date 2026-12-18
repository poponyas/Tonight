package com.example.tonight.feature.statistics.presentation

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tonight.R
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.statistics.domain.model.ActivityStatistics
import com.example.tonight.feature.statistics.domain.model.StatisticsPeriod
import com.example.tonight.feature.statistics.domain.result.StatisticsResult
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

enum class StatisticsSection(@get:StringRes val label: Int) {
    Personal(R.string.statistics_personal),
    Categories(R.string.statistics_categories),
    Summary(R.string.statistics_admin_summary),
    Waitlist(R.string.statistics_admin_waitlist),
}

data class ActivityStatisticsUiState(
    val admin: Boolean,
    val sections: List<StatisticsSection>,
    val section: StatisticsSection,
    val month: YearMonth,
    val period: StatisticsPeriod,
    val cityId: Long?,
    val cityName: String?,
    val result: StatisticsResult<ActivityStatistics>? = null,
)

@HiltViewModel
class ActivityStatisticsViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val getStatistics: GetActivityStatisticsUseCase,
) : ViewModel() {
    private val admin = savedState.get<Boolean>("admin") == true
    private val sections = if (admin) {
        listOf(StatisticsSection.Summary, StatisticsSection.Waitlist)
    } else {
        listOf(StatisticsSection.Personal, StatisticsSection.Categories)
    }
    private val currentMonth = YearMonth.now(ZoneOffset.UTC)
    private val state = MutableStateFlow(
        ActivityStatisticsUiState(
            admin = admin,
            sections = sections,
            section = sections.firstOrNull { it.name == savedState.get<String>("section") } ?: sections.first(),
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

    fun processCommand(command: ActivityStatisticsCommand) {
        when (command) {
            is ActivityStatisticsCommand.SelectSection -> selectSection(command.section)
            is ActivityStatisticsCommand.ChangeMonth -> changeMonth(command.offset)
            is ActivityStatisticsCommand.ChangePeriod -> changePeriod(command.period)
            is ActivityStatisticsCommand.SelectCity -> selectCity(command.city)
            ActivityStatisticsCommand.Retry -> retry()
        }
    }

    private fun selectSection(section: StatisticsSection) {
        if (section !in sections || section == state.value.section) return
        savedState["section"] = section.name
        reload(state.value.copy(section = section))
    }

    private fun changeMonth(offset: Long) {
        val month = state.value.month.plusMonths(offset)
        if (month.year !in 1..9999) return
        savedState["month"] = month.toString()
        reload(state.value.copy(month = month))
    }

    private fun changePeriod(period: StatisticsPeriod) {
        if (period.from > period.through || period == state.value.period) return
        savedState["from"] = period.from.toString()
        savedState["through"] = period.through.toString()
        reload(state.value.copy(period = period))
    }

    private fun selectCity(city: City?) {
        if (city?.id == state.value.cityId) return
        savedState["cityId"] = city?.id
        savedState["cityName"] = city?.name
        reload(state.value.copy(cityId = city?.id, cityName = city?.name))
    }

    private fun retry() = reload(state.value)

    private fun reload(filters: ActivityStatisticsUiState) {
        request?.cancel()
        state.value = filters.copy(result = null)
        request = viewModelScope.launch {
            val result = when (filters.section) {
                StatisticsSection.Personal -> getStatistics.personal(filters.month)
                StatisticsSection.Categories -> getStatistics.categories(filters.period, filters.cityId)
                StatisticsSection.Summary -> getStatistics.summary(filters.period)
                StatisticsSection.Waitlist -> getStatistics.waitlist(filters.period, filters.cityId)
            }
            ensureActive()
            state.value = filters.copy(result = result)
        }
    }
}

sealed interface ActivityStatisticsCommand {
    data class SelectSection(val section: StatisticsSection) : ActivityStatisticsCommand
    data class ChangeMonth(val offset: Long) : ActivityStatisticsCommand
    data class ChangePeriod(val period: StatisticsPeriod) : ActivityStatisticsCommand
    data class SelectCity(val city: City?) : ActivityStatisticsCommand
    data object Retry : ActivityStatisticsCommand
}
