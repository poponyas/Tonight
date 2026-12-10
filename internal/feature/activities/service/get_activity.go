package activities_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) GetActivity(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
) (domain.ActivityDetails, error) {
	if userID == uuid.Nil {
		return domain.ActivityDetails{}, core_errors.ErrUnauthorized
	}
	if activityID <= 0 {
		return domain.ActivityDetails{}, fmt.Errorf("activity ID must be positive: %w", core_errors.ErrInvalidRequest)
	}

	activityDetails, err := s.activitiesRepository.GetActivity(ctx, activityID, userID)
	if err != nil {
		return domain.ActivityDetails{}, fmt.Errorf("get activity: %w", err)
	}

	return activityDetails, nil
}
