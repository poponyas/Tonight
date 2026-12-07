package profile_transport

import (
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_nullable "github.com/poponyas/Tonight/internal/core/nullable"
	profile_service "github.com/poponyas/Tonight/internal/feature/profile/service"
)

type CityDTO struct {
	ID         int64  `json:"id"`
	Name       string `json:"name"`
	RegionName string `json:"region_name"`
}
type ProfileDTO struct {
	UserID             uuid.UUID     `json:"user_id"`
	DisplayName        string        `json:"display_name"`
	City               CityDTO       `json:"city"`
	Bio                *string       `json:"bio"`
	UpdatedAt          time.Time     `json:"updated_at"`
	Interests          []InterestDTO `json:"interests"`
	AvatarURL          *string       `json:"avatar_url"`
	AvatarURLExpiresAt *time.Time    `json:"avatar_url_expires_at"`
}

type PatchInput struct {
	DisplayName core_nullable.Nullable[string] `json:"display_name"`
	CityID      core_nullable.Nullable[int64]  `json:"city_id"`
	Bio         core_nullable.Nullable[string] `json:"bio"`
}

type UpdateInterestsInput struct {
	InterestIDs []int64 `json:"interest_ids"`
}

type InterestDTO struct {
	ID         int64  `json:"id"`
	Name       string `json:"name"`
	CategoryID int64  `json:"category_id"`
	IsActive   bool   `json:"is_active"`
}

type InterestsDTO struct {
	Interests []InterestDTO `json:"interests"`
}

func newInterestsDTO(interests []domain.Interest) []InterestDTO {
	result := make([]InterestDTO, 0, len(interests))
	for _, interest := range interests {
		result = append(result, InterestDTO{ID: interest.ID, Name: interest.Name, CategoryID: interest.CategoryID, IsActive: interest.IsActive})
	}
	return result
}

func newProfileDTO(result profile_service.ProfileResult) ProfileDTO {
	profile, city := result.Profile, result.City
	return ProfileDTO{
		UserID:             profile.UserID,
		DisplayName:        profile.DisplayName,
		City:               CityDTO{ID: city.ID, Name: city.Name, RegionName: city.RegionName},
		Bio:                profile.Bio,
		UpdatedAt:          profile.UpdatedAt,
		Interests:          newInterestsDTO(profile.Interests),
		AvatarURL:          result.AvatarURL,
		AvatarURLExpiresAt: result.AvatarURLExpiresAt,
	}
}
