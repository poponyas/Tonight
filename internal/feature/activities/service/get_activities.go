package activities_service

import (
	"context"
	"fmt"
	"strings"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) GetActivities(
	ctx context.Context,
	filter domain.ActivitiesFilter,
) (domain.ActivitiesPage, error) {
	if filter.CityID != nil && *filter.CityID <= 0 {
		return domain.ActivitiesPage{}, fmt.Errorf("city_id must be positive: %w", core_errors.ErrInvalidRequest)
	}
	if filter.CategoryID != nil && *filter.CategoryID <= 0 {
		return domain.ActivitiesPage{}, fmt.Errorf("category_id must be positive: %w", core_errors.ErrInvalidRequest)
	}
	if filter.InterestID != nil && *filter.InterestID <= 0 {
		return domain.ActivitiesPage{}, fmt.Errorf("interest_id must be positive: %w", core_errors.ErrInvalidRequest)
	}
	if filter.StartsFrom != nil && filter.StartsTo != nil && !filter.StartsFrom.Before(*filter.StartsTo) {
		return domain.ActivitiesPage{}, fmt.Errorf("starts_from must be earlier than starts_to: %w", core_errors.ErrInvalidRequest)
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

	search := ""
	if filter.Search != nil {
		search = strings.TrimSpace(*filter.Search)
	}

	sort := "starts_at"
	if filter.Sort != nil {
		sort = strings.TrimSpace(*filter.Sort)
	}
	if sort != "starts_at" && sort != "created_at" {
		return domain.ActivitiesPage{}, fmt.Errorf("sort must be starts_at or created_at: %w", core_errors.ErrInvalidRequest)
	}

	items, err := s.activitiesRepository.GetActivities(ctx, domain.ActivitiesQuery{
		CityID:     filter.CityID,
		CategoryID: filter.CategoryID,
		InterestID: filter.InterestID,
		Search:     search,
		Sort:       sort,
		StartsFrom: filter.StartsFrom,
		StartsTo:   filter.StartsTo,
		Limit:      limit + 1,
		Offset:     offset,
	})
	if err != nil {
		return domain.ActivitiesPage{}, fmt.Errorf("get activities: %w", err)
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
