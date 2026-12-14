package com.example.tonight.feature.feed.data.mapper

import com.example.tonight.feature.feed.domain.model.ActivityPatch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

internal fun ActivityPatch.toJson(): JsonObject = buildJsonObject {
    title?.let { put("title", it) }
    description?.let { change ->
        if (change.value == null) put("description", JsonNull) else put("description", change.value)
    }
    cityId?.let { put("city_id", it) }
    interestIds?.let { ids -> putJsonArray("interest_ids") { ids.forEach { add(it) } } }
    locationText?.let { put("location_text", it) }
    startsAt?.let { put("starts_at", it.toInstant().toString()) }
    endsAt?.let { change ->
        val value = change.value?.toInstant()?.toString()
        if (value == null) put("ends_at", JsonNull) else put("ends_at", value)
    }
    capacity?.let { put("capacity", it) }
}
