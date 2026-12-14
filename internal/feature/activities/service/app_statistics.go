package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) AppStatistics(
	ctx context.Context,
	filter domain.AppStatisticsFilter,
) (domain.AppStatistics, error) {
	if filter.DateFrom.IsZero() || filter.DateTo.IsZero() {
		return domain.AppStatistics{}, fmt.Errorf("date_from and date_to are required: %w", core_errors.ErrInvalidRequest)
	}
	dateFrom, dateTo := filter.DateFrom.UTC(), filter.DateTo.UTC()
	for _, date := range []time.Time{dateFrom, dateTo} {
		if date.Year() < 1 || date.Year() > 9999 || date.Hour() != 0 || date.Minute() != 0 || date.Second() != 0 || date.Nanosecond() != 0 {
			return domain.AppStatistics{}, fmt.Errorf("statistics bounds must be dates at midnight UTC: %w", core_errors.ErrInvalidRequest)
		}
	}
	if !dateFrom.Before(dateTo) {
		return domain.AppStatistics{}, fmt.Errorf("date_from must be earlier than date_to: %w", core_errors.ErrInvalidRequest)
	}
	statistics, err := s.activitiesRepository.AppStatistics(ctx, dateFrom, dateTo)
	if err != nil {
		return domain.AppStatistics{}, fmt.Errorf("get application statistics: %w", err)
	}
	return statistics, nil
}
