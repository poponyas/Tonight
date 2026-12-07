package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) JoinActivity(
	ctx context.Context,
	activityID uuid.UUID,
	userID uuid.UUID,
	allowWaitlist bool,
) (domain.Registration, error) {
	if userID == uuid.Nil {
		return domain.Registration{}, core_errors.ErrUnauthorized
	}
	if activityID == uuid.Nil {
		return domain.Registration{}, fmt.Errorf("activity ID must not be nil: %w", core_errors.ErrInvalidRequest)
	}

	registration, err := s.activitiesRepository.JoinActivity(
		ctx,
		activityID,
		userID,
		func(data domain.JoinActivityData) (domain.Registration, error) {
			if data.Activity.CancelledAt != nil {
				return domain.Registration{}, core_errors.ErrActivityCancelled
			}
			if !data.Activity.StartsAt.After(time.Now()) {
				return domain.Registration{}, core_errors.ErrActivityStarted
			}
			if data.HasActiveRegistration {
				return domain.Registration{}, core_errors.ErrAlreadyRegistered
			}

			activityEndsAt := data.Activity.StartsAt.Add(2 * time.Hour)
			if data.Activity.EndsAt != nil {
				activityEndsAt = *data.Activity.EndsAt
			}
			for _, interval := range data.Schedule {
				intervalEndsAt := interval.StartsAt.Add(2 * time.Hour)
				if interval.EndsAt != nil {
					intervalEndsAt = *interval.EndsAt
				}
				if !data.Activity.StartsAt.After(intervalEndsAt) && !interval.StartsAt.After(activityEndsAt) {
					return domain.Registration{}, core_errors.ErrScheduleConflict
				}
			}

			availablePlaces := int64(data.Activity.Capacity) - data.ConfirmedCount
			if availablePlaces > 0 && !data.HasWaitlist {
				return domain.NewRegistration(activityID, userID, domain.RegistrationConfirmed)
			}
			if allowWaitlist {
				return domain.NewRegistration(activityID, userID, domain.RegistrationWaitlisted)
			}
			return domain.Registration{}, core_errors.ErrWaitlistRequired
		},
	)
	if err != nil {
		return domain.Registration{}, fmt.Errorf("join activity: %w", err)
	}

	return registration, nil
}
