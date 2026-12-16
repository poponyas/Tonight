package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) RelevanceOfCategoriesByCity(
	ctx context.Context,
	filter domain.CategoryCityStatisticsFilter,
) ([]domain.CategoryCityStatistics, error) {
	if filter.DateFrom.IsZero() || filter.DateTo.IsZero() {
		return nil, fmt.Errorf("date_from and date_to are required: %w", core_errors.ErrInvalidRequest)
	}
	dateFrom, dateTo := filter.DateFrom.UTC(), filter.DateTo.UTC()
	for _, date := range []time.Time{dateFrom, dateTo} {
		if date.Year() < 1 || date.Year() > 9999 || date.Hour() != 0 || date.Minute() != 0 || date.Second() != 0 || date.Nanosecond() != 0 {
			return nil, fmt.Errorf("statistics bounds must be dates at midnight UTC: %w", core_errors.ErrInvalidRequest)
		}
	}
	if !dateFrom.Before(dateTo) {
		return nil, fmt.Errorf("date_from must be earlier than date_to: %w", core_errors.ErrInvalidRequest)
	}
	if filter.CityID != nil && *filter.CityID <= 0 {
		return nil, core_errors.ErrInvalidCity
	}
	minActivities := int64(1)
	if filter.MinActivities != nil {
		minActivities = *filter.MinActivities
	}
	if minActivities < 1 {
		return nil, fmt.Errorf("min_activities must be positive: %w", core_errors.ErrInvalidRequest)
	}

	statistics, err := s.activitiesRepository.RelevanceOfCategoriesByCity(ctx, dateFrom, dateTo, filter.CityID, minActivities)
	if err != nil {
		return nil, fmt.Errorf("get category statistics by city: %w", err)
	}
	if statistics == nil {
		statistics = make([]domain.CategoryCityStatistics, 0)
	}
	return statistics, nil
}
