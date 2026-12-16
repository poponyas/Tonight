package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) WaitlistStatistics(
	ctx context.Context,
	filter domain.WaitlistStatisticsFilter,
) ([]domain.WaitlistWeekStatistics, error) {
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
	statistics, err := s.activitiesRepository.WaitlistStatistics(ctx, dateFrom, dateTo, filter.CityID)
	if err != nil {
		return nil, fmt.Errorf("get waitlist statistics: %w", err)
	}
	if statistics == nil {
		statistics = make([]domain.WaitlistWeekStatistics, 0)
	}
	return statistics, nil
}
