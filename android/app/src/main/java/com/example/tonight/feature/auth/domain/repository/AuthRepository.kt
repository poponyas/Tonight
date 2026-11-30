package com.example.tonight.feature.auth.domain.repository

interface AuthRepository {
    fun login(email: String, password: String)
}
