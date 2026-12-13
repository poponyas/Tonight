package com.example.tonight.feature.feed.presentation

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActivityCatalogUpdates @Inject constructor() {

    private val _changes = MutableSharedFlow<ChangedCategory>()
    internal val changes = _changes.asSharedFlow()

    internal suspend fun notifyChanged(cityId: Long, categoryId: Long) {
        _changes.emit(ChangedCategory(cityId, categoryId))
    }

    internal data class ChangedCategory(val cityId: Long, val categoryId: Long)
}
