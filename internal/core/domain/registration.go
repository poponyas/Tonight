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
	ID                 int64
	ActivityID         int64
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

func NewRegistration(activityID int64, userID uuid.UUID, state RegistrationState) (Registration, error) {
	if userID == uuid.Nil {
		return Registration{}, core_errors.ErrUnauthorized
	}
	if activityID <= 0 {
		return Registration{}, fmt.Errorf("activity ID must be positive: %w", core_errors.ErrInvalidRequest)
	}
	if state != RegistrationConfirmed && state != RegistrationWaitlisted {
		return Registration{}, fmt.Errorf("new registration state must be confirmed or waitlisted: %w", core_errors.ErrInvalidRequest)
	}

	now := time.Now().UTC().Truncate(time.Microsecond)
	registration := Registration{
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
