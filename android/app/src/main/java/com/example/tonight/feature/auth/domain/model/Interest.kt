package com.example.tonight.feature.auth.domain.model

data class Interest(
    val id: Long,
    val categoryId: Long,
    val name: String,
    val isActive: Boolean
)
