package com.example.tonight.navigation

import kotlinx.serialization.Serializable

@Serializable
data object Feed

@Serializable
data object MyActivitiesRoute

@Serializable
data class ActivityStatisticsRoute(val admin: Boolean = false)

@Serializable
data object StatisticsCityRoute

@Serializable
data object CreateActivityRoute

@Serializable
data object CreateActivityCityRoute

@Serializable
data object FeedCityRoute

@Serializable
data class ActivityDetailsRoute(val activityId: Long)

@Serializable
data class EditActivityRoute(val activityId: Long)

@Serializable
data object EditActivityCityRoute

const val ACTIVITY_EDIT_SAVED = "activityEditSaved"

@Serializable
data object ProfileRoute

@Serializable
data class OtherProfileRoute(val userId: String)

@Serializable
data object EditProfileInterestsRoute

@Serializable
data object EditProfileCityRoute
