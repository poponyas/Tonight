package activities_service

import (
	"context"
	"fmt"
	"strings"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) GetMyActivities(
	ctx context.Context,
	userID uuid.UUID,
	filter domain.MyActivitiesFilter,
) (domain.ActivitiesPage, error) {
	if userID == uuid.Nil {
		return domain.ActivitiesPage{}, core_errors.ErrUnauthorized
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

	scope := "confirmed"
	if filter.Scope != nil {
		scope = strings.TrimSpace(*filter.Scope)
	}
	switch scope {
	case "organized", "confirmed", "waitlisted", "history":
	default:
		return domain.ActivitiesPage{}, fmt.Errorf("scope must be organized, confirmed, waitlisted or history: %w", core_errors.ErrInvalidRequest)
	}

	items, err := s.activitiesRepository.GetMyActivities(ctx, userID,
		domain.MyActivitiesQuery{
			Scope:  scope,
			Limit:  limit + 1,
			Offset: offset,
		})
	if err != nil {
		return domain.ActivitiesPage{}, fmt.Errorf("get my activities: %w", err)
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
