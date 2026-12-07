package activities_transport

import (
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type JoinActivityInput struct {
	AllowWaitlist bool `json:"allow_waitlist"`
}

type RegistrationOutput struct {
	ID                 uuid.UUID  `json:"id"`
	ActivityID         uuid.UUID  `json:"activity_id"`
	UserID             uuid.UUID  `json:"user_id"`
	State              string     `json:"state"`
	CreatedAt          time.Time  `json:"created_at"`
	WaitlistedAt       *time.Time `json:"waitlisted_at"`
	ConfirmedAt        *time.Time `json:"confirmed_at"`
	CancelledAt        *time.Time `json:"cancelled_at"`
	CancellationReason *string    `json:"cancellation_reason"`
}

func newRegistrationOutput(registration domain.Registration) RegistrationOutput {
	return RegistrationOutput{
		ID:                 registration.ID,
		ActivityID:         registration.ActivityID,
		UserID:             registration.UserID,
		State:              string(registration.State),
		CreatedAt:          registration.CreatedAt,
		WaitlistedAt:       registration.WaitlistedAt,
		ConfirmedAt:        registration.ConfirmedAt,
		CancelledAt:        registration.CancelledAt,
		CancellationReason: registration.CancellationReason,
	}
}
