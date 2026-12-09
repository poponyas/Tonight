package activities_transport

import (
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type ActivityInterestOutput struct {
	ID   int64  `json:"id"`
	Name string `json:"name"`
}

type ActivityDetailsOutput struct {
	ID                 uuid.UUID                `json:"id"`
	OrganizerID        uuid.UUID                `json:"organizer_id"`
	CategoryID         int64                    `json:"category_id"`
	CategoryName       string                   `json:"category_name"`
	CityID             int64                    `json:"city_id"`
	CityName           string                   `json:"city_name"`
	Title              string                   `json:"title"`
	Description        *string                  `json:"description"`
	LocationText       string                   `json:"location_text"`
	StartsAt           time.Time                `json:"starts_at"`
	EndsAt             *time.Time               `json:"ends_at"`
	Capacity           int                      `json:"capacity"`
	CancelledAt        *time.Time               `json:"cancelled_at"`
	CancellationReason *string                  `json:"cancellation_reason"`
	CreatedAt          time.Time                `json:"created_at"`
	UpdatedAt          time.Time                `json:"updated_at"`
	Interests          []ActivityInterestOutput `json:"interests"`
	ConfirmedCount     int64                    `json:"confirmed_count"`
	AvailablePlaces    int64                    `json:"available_places"`
	ParticipationState *string                  `json:"participation_state"`
}

func newActivityDetailsOutput(details domain.ActivityDetails) ActivityDetailsOutput {
	interests := make([]ActivityInterestOutput, len(details.Interests))
	for i, interest := range details.Interests {
		interests[i] = ActivityInterestOutput{
			ID:   interest.ID,
			Name: interest.Name,
		}
	}

	return ActivityDetailsOutput{
		ID:                 details.ID,
		OrganizerID:        details.OrganizerID,
		CategoryID:         details.CategoryID,
		CategoryName:       details.CategoryName,
		CityID:             details.CityID,
		CityName:           details.CityName,
		Title:              details.Title,
		Description:        details.Description,
		LocationText:       details.LocationText,
		StartsAt:           details.StartsAt,
		EndsAt:             details.EndsAt,
		Capacity:           details.Capacity,
		CancelledAt:        details.CancelledAt,
		CancellationReason: details.CancellationReason,
		CreatedAt:          details.CreatedAt,
		UpdatedAt:          details.UpdatedAt,
		Interests:          interests,
		ConfirmedCount:     details.ConfirmedCount,
		AvailablePlaces:    details.AvailablePlaces,
		ParticipationState: details.ActivityAvailableState,
	}
}
