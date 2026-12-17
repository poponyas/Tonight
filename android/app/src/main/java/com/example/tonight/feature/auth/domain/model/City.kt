package com.example.tonight.feature.auth.domain.model

import java.time.DateTimeException
import java.time.ZoneId

data class City(
    val id: Long,
    val name: String,
    val regionName: String,
    val timeZone: String? = null,
)

internal fun City?.zoneId(fallback: ZoneId = ZoneId.systemDefault()): ZoneId =
    try {
        this?.timeZone?.let(ZoneId::of) ?: fallback
    } catch (_: DateTimeException) {
        fallback
    }
