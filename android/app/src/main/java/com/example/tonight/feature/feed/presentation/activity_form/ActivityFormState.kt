package com.example.tonight.feature.feed.presentation.activity_form

import com.example.tonight.feature.auth.domain.model.Category
import com.example.tonight.feature.auth.domain.model.City
import com.example.tonight.feature.auth.domain.model.Interest
import com.example.tonight.feature.feed.domain.model.NewActivity
import com.example.tonight.feature.feed.domain.result.ActivityResult
import java.time.Instant
import java.time.OffsetDateTime

private const val TITLE_LIMIT = 150
private const val LOCATION_LIMIT = 300
private const val DESCRIPTION_LIMIT = 2000

internal data class ActivityFormDraft(
    val title: String = "",
    val category: Category? = null,
    val city: City? = null,
    val locationText: String = "",
    val startsAt: OffsetDateTime? = null,
    val endsAt: OffsetDateTime? = null,
    val capacity: String = "",
    val interestIds: Set<Long> = emptySet(),
    val description: String = "",
) {
    fun validationErrors(now: Instant): Set<ActivityFormField> = buildSet {
        if (title.trim().characterCount() !in 1..TITLE_LIMIT) add(ActivityFormField.Title)
        if (category == null || !category.isActive || category.id <= 0) add(ActivityFormField.Category)
        if (city == null || city.id <= 0) add(ActivityFormField.City)
        if (locationText.trim().characterCount() !in 1..LOCATION_LIMIT) add(ActivityFormField.Location)
        if (startsAt == null || !startsAt.toInstant().isAfter(now)) add(ActivityFormField.StartsAt)
        if (startsAt != null && endsAt != null && !endsAt.isAfter(startsAt)) add(ActivityFormField.EndsAt)
        if ((capacity.trim().toIntOrNull() ?: 0) <= 0) add(ActivityFormField.Capacity)
        if (description.trim().characterCount() > DESCRIPTION_LIMIT) add(ActivityFormField.Description)
    }

    fun toNewActivity(): NewActivity = NewActivity(
        title = title.trim(),
        description = description.trim().ifEmpty { null },
        cityId = requireNotNull(city).id,
        categoryId = requireNotNull(category).id,
        interestIds = interestIds.toList(),
        locationText = locationText.trim(),
        startsAt = requireNotNull(startsAt),
        endsAt = endsAt,
        capacity = capacity.trim().toInt(),
    )
}

private fun String.characterCount(): Int = codePointCount(0, length)

internal enum class ActivityFormField {
    Title, Category, City, Location, StartsAt, EndsAt, Capacity, Description
}

internal sealed interface ActivityFormOptions<out T> {
    data object Loading : ActivityFormOptions<Nothing>
    data object Error : ActivityFormOptions<Nothing>
    data class Ready<T>(val items: List<T>) : ActivityFormOptions<T>
}

internal data class ActivityFormState(
    val draft: ActivityFormDraft = ActivityFormDraft(),
    val categories: ActivityFormOptions<Category> = ActivityFormOptions.Loading,
    val interests: ActivityFormOptions<Interest>? = null,
    val isLoadingCity: Boolean = true,
    val hasCityError: Boolean = false,
    val isSaving: Boolean = false,
    val fieldErrors: Set<ActivityFormField> = emptySet(),
    val submitError: ActivityResult.Error? = null,
    val savedActivityId: Long? = null,
) {
    val isLocked: Boolean get() = isSaving || savedActivityId != null
}
