package activities_transport

import (
	"slices"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type CreateActivityInput struct {
	Title        string     `json:"title"`
	Description  *string    `json:"description"`
	CityID       int64      `json:"city_id"`
	CategoryID   int64      `json:"category_id"`
	InterestIDs  []int64    `json:"interest_ids"`
	LocationText string     `json:"location_text"`
	StartsAt     time.Time  `json:"starts_at"`
	EndsAt       *time.Time `json:"ends_at"`
	Capacity     int        `json:"capacity"`
}

type ActivityOutput struct {
	ID                 int64      `json:"id"`
	OrganizerID        uuid.UUID  `json:"organizer_id"`
	CategoryID         int64      `json:"category_id"`
	CityID             int64      `json:"city_id"`
	Title              string     `json:"title"`
	Description        *string    `json:"description"`
	LocationText       string     `json:"location_text"`
	StartsAt           time.Time  `json:"starts_at"`
	EndsAt             *time.Time `json:"ends_at"`
	Capacity           int        `json:"capacity"`
	CancelledAt        *time.Time `json:"cancelled_at"`
	CancellationReason *string    `json:"cancellation_reason"`
	CreatedAt          time.Time  `json:"created_at"`
	UpdatedAt          time.Time  `json:"updated_at"`
	InterestIDs        []int64    `json:"interest_ids"`
}

func createActivityInputToDomain(input CreateActivityInput, organizerID uuid.UUID) domain.Activity {
	return domain.Activity{
		OrganizerID:  organizerID,
		CategoryID:   input.CategoryID,
		CityID:       input.CityID,
		Title:        input.Title,
		Description:  input.Description,
		LocationText: input.LocationText,
		StartsAt:     input.StartsAt,
		EndsAt:       input.EndsAt,
		Capacity:     input.Capacity,
		InterestIDs:  slices.Clone(input.InterestIDs),
	}
}

func newActivityOutput(activity domain.Activity) ActivityOutput {
	interestIDs := make([]int64, len(activity.InterestIDs))
	copy(interestIDs, activity.InterestIDs)

	return ActivityOutput{
		ID:                 activity.ID,
		OrganizerID:        activity.OrganizerID,
		CategoryID:         activity.CategoryID,
		CityID:             activity.CityID,
		Title:              activity.Title,
		Description:        activity.Description,
		LocationText:       activity.LocationText,
		StartsAt:           activity.StartsAt,
		EndsAt:             activity.EndsAt,
		Capacity:           activity.Capacity,
		CancelledAt:        activity.CancelledAt,
		CancellationReason: activity.CancellationReason,
		CreatedAt:          activity.CreatedAt,
		UpdatedAt:          activity.UpdatedAt,
		InterestIDs:        interestIDs,
	}
}
