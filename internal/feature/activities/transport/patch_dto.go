package activities_transport

import (
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_nullable "github.com/poponyas/Tonight/internal/core/nullable"
)

type PatchActivity struct {
	Title        core_nullable.Nullable[string]    `json:"title"`
	Description  core_nullable.Nullable[string]    `json:"description"`
	LocationText core_nullable.Nullable[string]    `json:"location_text"`
	CityID       core_nullable.Nullable[int64]     `json:"city_id"`
	StartsAt     core_nullable.Nullable[time.Time] `json:"starts_at"`
	EndsAt       core_nullable.Nullable[time.Time] `json:"ends_at"`
	Capacity     core_nullable.Nullable[int]       `json:"capacity"`
	InterestIDs  core_nullable.Nullable[[]int64]   `json:"interest_ids"`
}

func patchActivityInputToDomain(input PatchActivity) domain.ActivityPatch {
	return domain.ActivityPatch{
		Title:        input.Title,
		Description:  input.Description,
		LocationText: input.LocationText,
		CityID:       input.CityID,
		StartsAt:     input.StartsAt,
		EndsAt:       input.EndsAt,
		Capacity:     input.Capacity,
		InterestIDs:  input.InterestIDs,
	}
}
