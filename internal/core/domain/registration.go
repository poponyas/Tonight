package domain

import (
	"fmt"
	"time"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

type RegistrationState string

const (
	RegistrationConfirmed  RegistrationState = "confirmed"
	RegistrationWaitlisted RegistrationState = "waitlisted"
	RegistrationCancelled  RegistrationState = "cancelled"
)

type Registration struct {
	ID                 uuid.UUID
	ActivityID         uuid.UUID
	UserID             uuid.UUID
	State              RegistrationState
	CreatedAt          time.Time
	WaitlistedAt       *time.Time
	ConfirmedAt        *time.Time
	CancelledAt        *time.Time
	CancellationReason *string
}

type JoinActivityData struct {
	Activity              Activity
	HasActiveRegistration bool
	ConfirmedCount        int64
	HasWaitlist           bool
	Schedule              []ActivityInterval
}

func NewRegistration(activityID, userID uuid.UUID, state RegistrationState) (Registration, error) {
	if userID == uuid.Nil {
		return Registration{}, core_errors.ErrUnauthorized
	}
	if activityID == uuid.Nil {
		return Registration{}, fmt.Errorf("activity ID must not be nil: %w", core_errors.ErrInvalidRequest)
	}
	if state != RegistrationConfirmed && state != RegistrationWaitlisted {
		return Registration{}, fmt.Errorf("new registration state must be confirmed or waitlisted: %w", core_errors.ErrInvalidRequest)
	}

	now := time.Now().UTC().Truncate(time.Microsecond)
	registration := Registration{
		ID:         uuid.New(),
		ActivityID: activityID,
		UserID:     userID,
		State:      state,
		CreatedAt:  now,
	}
	if state == RegistrationConfirmed {
		registration.ConfirmedAt = &now
	} else {
		registration.WaitlistedAt = &now
	}
	return registration, nil
}
