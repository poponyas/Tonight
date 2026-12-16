package activities_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) GetFutureActivities(
	ctx context.Context,
	userID uuid.UUID,
	filter domain.FutureActivitiesFilter,
) (domain.ActivitiesPage, error) {
	if userID == uuid.Nil {
		return domain.ActivitiesPage{}, core_errors.ErrUnauthorized
	}
	if filter.CityID <= 0 {
		return domain.ActivitiesPage{}, core_errors.ErrInvalidCity
	}
	if filter.TimeFrom.IsZero() {
		return domain.ActivitiesPage{}, fmt.Errorf("time_from is required: %w", core_errors.ErrInvalidRequest)
	}
	if filter.TimeTo != nil && !filter.TimeFrom.Before(*filter.TimeTo) {
		return domain.ActivitiesPage{}, fmt.Errorf("time_from must be earlier than time_to: %w", core_errors.ErrInvalidRequest)
	}

	limit := 20
	if filter.Limit != nil {
		limit = *filter.Limit
	}
	if limit < 1 || limit > 100 {
		return domain.ActivitiesPage{}, fmt.Errorf("limit must be between 1 and 100: %w", core_errors.ErrInvalidRequest)
	}
	offset := 0
	if filter.Offset != nil {
		offset = *filter.Offset
	}
	if offset < 0 {
		return domain.ActivitiesPage{}, fmt.Errorf("offset must not be negative: %w", core_errors.ErrInvalidRequest)
	}

	items, err := s.activitiesRepository.GetFutureActivities(ctx, userID, domain.FutureActivitiesQuery{
		CityID:   filter.CityID,
		TimeFrom: filter.TimeFrom,
		TimeTo:   filter.TimeTo,
		Limit:    limit + 1,
		Offset:   offset,
	})
	if err != nil {
		return domain.ActivitiesPage{}, fmt.Errorf("get available future activities: %w", err)
	}

	hasMore := len(items) > limit
	if hasMore {
		items = items[:limit]
	}
	if items == nil {
		items = make([]domain.ActivityListItem, 0)
	}
	return domain.ActivitiesPage{
		Items:   items,
		Limit:   limit,
		Offset:  offset,
		HasMore: hasMore,
	}, nil
}
