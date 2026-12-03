package profile_repository

import (
	"fmt"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func collectProfile(rows pgx.Rows) (domain.Profile, domain.City, error) {
	defer rows.Close()
	var profileModel ProfileModel
	var cityModel CityModel
	interests := make([]domain.Interest, 0)
	found := false
	for rows.Next() {
		var id, categoryID *int64
		var name *string
		var active *bool
		if err := rows.Scan(
			&profileModel.UserID, &profileModel.DisplayName, &profileModel.CityID, &profileModel.Bio, &profileModel.UpdatedAt,
			&profileModel.AvatarObjectKey,
			&cityModel.ID, &cityModel.Name, &cityModel.RegionName, &cityModel.TimeZone,
			&id, &categoryID, &name, &active,
		); err != nil {
			return domain.Profile{}, domain.City{}, fmt.Errorf("scan profile: %w", err)
		}
		found = true
		if id != nil {
			interests = append(interests, domain.Interest{ID: *id, CategoryID: *categoryID, Name: *name, IsActive: *active})
		}
	}
	if err := rows.Err(); err != nil {
		return domain.Profile{}, domain.City{}, fmt.Errorf("read profile: %w", err)
	}
	if !found {
		return domain.Profile{}, domain.City{}, core_errors.ErrNoRows
	}
	profile := fromProfileToDomain(profileModel)
	profile.Interests = interests
	return profile, cityModelToCityDomain(cityModel), nil
}
