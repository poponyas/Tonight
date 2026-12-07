package domain

import (
	"fmt"
	"math"
	"strings"
	"time"
	"unicode/utf8"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

type Activity struct {
	ID                 uuid.UUID
	OrganizerID        uuid.UUID
	CategoryID         int64
	CityID             int64
	Title              string
	Description        *string
	LocationText       string
	StartsAt           time.Time
	EndsAt             *time.Time
	Capacity           int
	CancelledAt        *time.Time
	CancellationReason *string
	CreatedAt          time.Time
	UpdatedAt          time.Time
	InterestIDs        []int64
}

type ActivityInterval struct {
	StartsAt time.Time
	EndsAt   *time.Time
}

func (a *Activity) Validate() error {
	if a == nil {
		return fmt.Errorf("activity must not be nil: %w", core_errors.ErrInvalidRequest)
	}
	if a.OrganizerID == uuid.Nil {
		return fmt.Errorf("organizer ID must not be nil: %w", core_errors.ErrUnauthorized)
	}
	if a.CategoryID <= 0 {
		return core_errors.ErrInvalidCategory
	}
	if a.CityID <= 0 {
		return core_errors.ErrInvalidCity
	}

	a.Title = strings.TrimSpace(a.Title)
	a.LocationText = strings.TrimSpace(a.LocationText)

	titleLen := utf8.RuneCountInString(a.Title)
	locationTextLen := utf8.RuneCountInString(a.LocationText)
	if titleLen < 1 || titleLen > 150 {
		return core_errors.ErrTitleInvalid
	}

	if a.Description != nil {
		description := strings.TrimSpace(*a.Description)
		if utf8.RuneCountInString(description) > 2000 {
			return core_errors.ErrDescriptionInvalid
		}
		a.Description = &description
	}

	if locationTextLen < 1 || locationTextLen > 300 {
		return core_errors.ErrLocationTextInvalid
	}

	if a.Capacity <= 0 || a.Capacity > math.MaxInt32 {
		return core_errors.ErrCapacityInvalid
	}

	seen := make(map[int64]struct{}, len(a.InterestIDs))
	for _, id := range a.InterestIDs {
		if id <= 0 {
			return fmt.Errorf("interest IDs must be positive: %w", core_errors.ErrInvalidRequest)
		}
		if _, duplicate := seen[id]; duplicate {
			return fmt.Errorf("interest IDs must be unique: %w", core_errors.ErrInvalidRequest)
		}
		seen[id] = struct{}{}
	}

	if !a.StartsAt.After(time.Now()) {
		return core_errors.ErrStartsAtInvalid
	}
	if a.EndsAt == nil {
		endsAt := a.StartsAt.Add(2 * time.Hour)
		a.EndsAt = &endsAt
	}
	if !a.EndsAt.After(a.StartsAt) {
		return core_errors.ErrEndsAtInvalid
	}
	return nil
}
