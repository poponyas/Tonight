package com.example.tonight.feature.feed.presentation.activity_form

import com.example.tonight.feature.auth.domain.model.Category
import com.example.tonight.feature.auth.domain.model.City
import com.example.tonight.feature.feed.domain.model.ActivityDetails
import com.example.tonight.feature.feed.domain.model.ActivityPatch
import com.example.tonight.feature.feed.domain.model.ActivityPatch.NullableChange

internal fun ActivityDetails.toEditDraft() = ActivityFormDraft(
    title = title,
    category = Category(id = categoryId, name = categoryName, isActive = true),
    city = City(id = cityId, name = cityName, regionName = "", timeZone = startsAt.offset.id),
    locationText = locationText,
    startsAt = startsAt,
    endsAt = endsAt ?: startsAt.plusHours(2),
    capacity = capacity.toString(),
    interestIds = interests.mapTo(mutableSetOf()) { it.id },
    description = description.orEmpty(),
)

internal fun ActivityFormDraft.changesFrom(original: ActivityFormDraft): ActivityPatch {
    val descriptionValue = description.trim()
    return ActivityPatch(
        title = title.trim().takeUnless { it == original.title.trim() },
        description = if (descriptionValue != original.description.trim()) {
            NullableChange(descriptionValue.ifEmpty { null })
        } else {
            null
        },
        cityId = city?.id?.takeUnless { it == original.city?.id },
        interestIds = interestIds.toList().takeUnless { interestIds == original.interestIds },
        locationText = locationText.trim().takeUnless { it == original.locationText.trim() },
        startsAt = startsAt?.takeUnless { it.toInstant() == original.startsAt?.toInstant() },
        endsAt = if (endsAt?.toInstant() != original.endsAt?.toInstant()) NullableChange(endsAt) else null,
        capacity = capacity.trim().toIntOrNull()?.takeUnless { it == original.capacity.toIntOrNull() },
    )
}
