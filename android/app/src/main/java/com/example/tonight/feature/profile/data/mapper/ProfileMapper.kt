package com.example.tonight.feature.profile.data.mapper

import com.example.tonight.feature.catalog.data.mapper.toInterests
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.profile.data.remote.ProfileDto
import com.example.tonight.feature.profile.domain.model.Profile
import java.util.UUID

fun ProfileDto.toEntity(): Profile {
    return Profile(
        userId = UUID.fromString(this.userId),
        displayName = this.displayName,
        city = City(id = city.id, name = city.name, regionName = city.regionName, timeZone = city.timeZone),
        bio = this.bio,
        interests = this.interests.toInterests(),
        avatarUrl = this.avatarUrl
    )
}
