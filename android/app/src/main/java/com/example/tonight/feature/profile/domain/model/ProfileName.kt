package com.example.tonight.feature.profile.domain.model

const val MAX_PROFILE_NAME_LENGTH = 80

fun String.isProfileNameTooLong(): Boolean = trim().let { it.codePointCount(0, it.length) > MAX_PROFILE_NAME_LENGTH }
