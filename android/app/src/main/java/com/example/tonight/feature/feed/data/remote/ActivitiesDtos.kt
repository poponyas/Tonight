package com.example.tonight.feature.feed.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
class CreateActivityRequestDto(
    @SerialName("title") val title: String,
    @SerialName("description") val description: String? = null,
    @SerialName("city_id") val cityId: Long,
    @SerialName("category_id") val categoryId: Long,
    @SerialName("interest_ids") val interestIds: List<Long> = emptyList(),
    @SerialName("location_text") val locationText: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("capacity") val capacity: Int,
)

@Serializable
class ActivityIdResponseDto(
    @SerialName("id") val id: Long,
)

@Serializable
class ActivityListItemResponseDto(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("city_id") val cityId: Long,
    @SerialName("category_id") val categoryId: Long,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String?,
    @SerialName("capacity") val capacity: Int,
    @SerialName("city_name") val cityName: String,
    @SerialName("category_name") val categoryName: String,
    @SerialName("confirmed_count") val confirmedCount: Long,
    @SerialName("available_places") val availablePlaces: Long,
)

@Serializable
class RecommendedActivitiesResponseDto(
    @SerialName("items") val items: List<ActivityListItemResponseDto>,
)

@Serializable
class ActivitiesPageResponseDto(
    @SerialName("items") val items: List<ActivityListItemResponseDto>,
    @SerialName("limit") val limit: Int,
    @SerialName("offset") val offset: Int,
    @SerialName("has_more") val hasMore: Boolean,
)

@Serializable
class ActivityDetailsResponseDto(
    @SerialName("id") val id: Long,
    @SerialName("organizer_id") val organizerId: String,
    @SerialName("category_id") val categoryId: Long,
    @SerialName("category_name") val categoryName: String,
    @SerialName("city_id") val cityId: Long,
    @SerialName("city_name") val cityName: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String?,
    @SerialName("location_text") val locationText: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String?,
    @SerialName("capacity") val capacity: Int,
    @SerialName("cancelled_at") val cancelledAt: String?,
    @SerialName("cancellation_reason") val cancellationReason: String?,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("interests") val interests: List<ActivityInterestResponseDto>,
    @SerialName("confirmed_count") val confirmedCount: Long,
    @SerialName("available_places") val availablePlaces: Long,
    @SerialName("participation_state") val participationState: String?,
)

@Serializable
class ActivityInterestResponseDto(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
)

@Serializable
class ActivityParticipantResponseDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_url") val avatarUrl: String?,
    @SerialName("avatar_url_expires_at") val avatarUrlExpiresAt: String?,
)

@Serializable
class ActivityParticipantsPageResponseDto(
    @SerialName("items") val items: List<ActivityParticipantResponseDto>,
    @SerialName("limit") val limit: Int,
    @SerialName("offset") val offset: Int,
    @SerialName("has_more") val hasMore: Boolean,
)

@Serializable
class JoinActivityRequestDto(
    @SerialName("allow_waitlist") val allowWaitlist: Boolean,
)

@Serializable
class ActivityRegistrationResponseDto(
    @SerialName("state") val state: String,
)
