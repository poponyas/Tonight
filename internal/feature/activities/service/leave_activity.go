package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) LeaveActivity(
	ctx context.Context,
	activityID uuid.UUID,
	userID uuid.UUID,
) error {
	if userID == uuid.Nil {
		return core_errors.ErrUnauthorized
	}
	if activityID == uuid.Nil {
		return fmt.Errorf("activity ID must not be nil: %w", core_errors.ErrInvalidRequest)
	}

	organizerID, err := s.activitiesRepository.GetOrganizerID(ctx, activityID)
	if err != nil {
		return fmt.Errorf("get organizer id: %w", err)
	}

	if userID == organizerID {
		return core_errors.ErrOrganizerCannotLeave
	}

	if err := s.activitiesRepository.LeaveActivity(ctx, activityID, userID,
		func(lad domain.LeaveActivityData) (bool, error) {
			if lad.CurrentRegistration == nil {
				return false, nil
			}
			if lad.Activity.CancelledAt != nil {
				return false, core_errors.ErrActivityCancelled
			}
			if lad.WaitlistHead == nil || !lad.WaitlistHeadUserActive || !lad.Activity.StartsAt.After(time.Now()) {
				return false, nil
			}

			confirmedAfterLeave := lad.ConfirmedCount
			if lad.CurrentRegistration.State == domain.RegistrationConfirmed {
				confirmedAfterLeave--
			}
			if confirmedAfterLeave >= int64(lad.Activity.Capacity) {
				return false, nil
			}

			activityEndsAt := lad.Activity.StartsAt.Add(2 * time.Hour)
			if lad.Activity.EndsAt != nil {
				activityEndsAt = *lad.Activity.EndsAt
			}
			for _, interval := range lad.WaitlistHeadSchedule {
				intervalEndsAt := interval.StartsAt.Add(2 * time.Hour)
				if interval.EndsAt != nil {
					intervalEndsAt = *interval.EndsAt
				}
				if !lad.Activity.StartsAt.After(intervalEndsAt) && !interval.StartsAt.After(activityEndsAt) {
					return false, nil
				}
			}
			return true, nil
		}); err != nil {
		return fmt.Errorf("leave activity: %w", err)
	}

	return nil
}
