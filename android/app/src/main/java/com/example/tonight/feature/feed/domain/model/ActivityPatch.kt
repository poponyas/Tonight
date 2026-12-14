package com.example.tonight.feature.feed.domain.model

import java.time.OffsetDateTime

data class ActivityPatch(
    val title: String? = null,
    val description: NullableChange<String>? = null,
    val cityId: Long? = null,
    val interestIds: List<Long>? = null,
    val locationText: String? = null,
    val startsAt: OffsetDateTime? = null,
    val endsAt: NullableChange<OffsetDateTime>? = null,
    val capacity: Int? = null,
) {
    // An absent change keeps the field. A change with a null value clears or resets it.
    data class NullableChange<T : Any>(val value: T?)
}
