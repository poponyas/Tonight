package com.example.tonight.feature.auth.domain.entities

data class Interest(
    val id: Long,
    val categoryId: Long,
    val name: String,
    val isActive: Boolean
)
