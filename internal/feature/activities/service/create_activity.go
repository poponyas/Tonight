package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) CreateActivity(
	ctx context.Context,
	activity domain.Activity,
) (domain.Activity, error) {
	activity.StartsAt = activity.StartsAt.Truncate(time.Microsecond)
	if activity.EndsAt != nil {
		endsAt := activity.EndsAt.Truncate(time.Microsecond)
		activity.EndsAt = &endsAt
	}
	if err := activity.Validate(); err != nil {
		return domain.Activity{}, fmt.Errorf("activity validate: %w", err)
	}
	activity.ID = uuid.New()

	response, err := s.activitiesRepository.CreateActivity(ctx, activity, func(schedule []domain.ActivityInterval) error {
		if !activity.StartsAt.After(time.Now()) {
			return core_errors.ErrStartsAtInvalid
		}
		for _, interval := range schedule {
			endsAt := interval.StartsAt.Add(2 * time.Hour)
			if interval.EndsAt != nil {
				endsAt = *interval.EndsAt
			}
			if !activity.StartsAt.After(endsAt) && !interval.StartsAt.After(*activity.EndsAt) {
				return core_errors.ErrScheduleConflict
			}
		}
		return nil
	})
	if err != nil {
		return domain.Activity{}, fmt.Errorf("create activity: %w", err)
	}

	return response, nil
}
