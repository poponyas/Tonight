package profile_repository

import (
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type CityModel struct {
	ID         int64  `db:"id"`
	Name       string `db:"name"`
	RegionName string `db:"region_name"`
	TimeZone   string `db:"time_zone"`
}

type ProfileModel struct {
	UserID          uuid.UUID `db:"user_id"`
	DisplayName     string    `db:"display_name"`
	CityID          int64     `db:"city_id"`
	Bio             *string   `db:"bio"`
	UpdatedAt       time.Time `db:"updated_at"`
	AvatarObjectKey *string   `db:"avatar_object_key"`
}

func cityModelToCityDomain(cityModel CityModel) domain.City {
	return domain.City{
		ID:         cityModel.ID,
		Name:       cityModel.Name,
		RegionName: cityModel.RegionName,
		TimeZone:   cityModel.TimeZone,
	}
}

func fromProfileToDomain(profileModel ProfileModel) domain.Profile {
	return domain.Profile{
		UserID:          profileModel.UserID,
		DisplayName:     profileModel.DisplayName,
		CityID:          profileModel.CityID,
		Bio:             profileModel.Bio,
		UpdatedAt:       profileModel.UpdatedAt,
		AvatarObjectKey: profileModel.AvatarObjectKey,
	}
}
