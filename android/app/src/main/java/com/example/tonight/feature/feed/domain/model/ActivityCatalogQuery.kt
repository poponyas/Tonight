package com.example.tonight.feature.feed.domain.model

data class ActivityCatalogQuery(
    val cityId: Long,
    val search: String? = null,
    val interestId: Long? = null,
    val sort: String = "starts_at",
    val startsFrom: String? = null,
    val startsTo: String? = null,
)
