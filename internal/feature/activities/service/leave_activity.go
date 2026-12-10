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
	activityID int64,
	userID uuid.UUID,
) error {
	if userID == uuid.Nil {
		return core_errors.ErrUnauthorized
	}
	if activityID <= 0 {
		return fmt.Errorf("activity ID must be positive: %w", core_errors.ErrInvalidRequest)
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
			return lad.CanPromoteWaitlistHead(time.Now()), nil
		}); err != nil {
		return fmt.Errorf("leave activity: %w", err)
	}

	return nil
}
