package com.example.tonight.feature.feed.presentation

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActivityCatalogUpdates @Inject constructor() {

    private val _changes = MutableSharedFlow<ChangedCategory>()
    val changes = _changes.asSharedFlow()

    suspend fun notifyChanged(cityId: Long, categoryId: Long) {
        _changes.emit(ChangedCategory(cityId, categoryId))
    }

    data class ChangedCategory(val cityId: Long, val categoryId: Long)
}
