package com.example.tonight.feature.auth.presentation.completion

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CitySelectionViewModel : ViewModel() {

    private val mockCities = listOf(
        CitySearchResult(id = 1L, name = "Казань", regionName = "Республика Татарстан")
    )

    private val _uiState = MutableStateFlow(CitySelectionUiState(results = mockCities))
    val uiState: StateFlow<CitySelectionUiState> = _uiState.asStateFlow()

    fun updateQuery(query: String) {
        val searchTerm = query.trim()
        val matches = mockCities.filter { it.name.contains(searchTerm, ignoreCase = true) }
        _uiState.update { it.copy(query = query, results = matches) }
    }

    fun selectCity(cityId: Long) {
        _uiState.update { it.copy(selectedCityId = cityId) }
    }
}

data class CitySelectionUiState(
    val query: String = "",
    val results: List<CitySearchResult> = emptyList(),
    val selectedCityId: Long? = null
)

data class CitySearchResult(val id: Long, val name: String, val regionName: String)
