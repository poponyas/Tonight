package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) DeleteActivity(
	ctx context.Context,
	userID uuid.UUID,
	activityID uuid.UUID,
) error {
	if userID == uuid.Nil {
		return core_errors.ErrUnauthorized
	}
	if activityID == uuid.Nil {
		return fmt.Errorf("activity ID must not be nil: %w", core_errors.ErrInvalidRequest)
	}

	if err := s.activitiesRepository.DeleteActivity(ctx, userID, activityID, func(activity domain.Activity) (bool, error) {
		if activity.OrganizerID != userID {
			return false, core_errors.ErrActivityForbidden
		}
		if activity.CancelledAt != nil {
			return false, nil
		}
		if !activity.StartsAt.After(time.Now()) {
			return false, core_errors.ErrActivityStarted
		}
		return true, nil
	}); err != nil {
		return fmt.Errorf("cancel activity: %w", err)
	}

	return nil
}
