package com.example.tonight.feature.catalog.domain.model

data class Interest(
    val id: Long,
    val categoryId: Long,
    val name: String,
    val isActive: Boolean
)
