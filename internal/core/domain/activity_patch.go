package domain

import (
	"time"

	core_nullable "github.com/poponyas/Tonight/internal/core/nullable"
)

type ActivityPatch struct {
	Title        core_nullable.Nullable[string]
	Description  core_nullable.Nullable[string]
	LocationText core_nullable.Nullable[string]
	CityID       core_nullable.Nullable[int64]
	StartsAt     core_nullable.Nullable[time.Time]
	EndsAt       core_nullable.Nullable[time.Time]
	Capacity     core_nullable.Nullable[int]
	InterestIDs  core_nullable.Nullable[[]int64]
}

type PatchActivityData struct {
	Activity             Activity
	HasOtherParticipants bool
	Schedule             []ActivityInterval
}
