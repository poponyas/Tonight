package activities_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) MyStatistics(
	ctx context.Context,
	userID uuid.UUID,
	year int64,
	month int64,
) (domain.MyActivityStatistics, error) {
	if userID == uuid.Nil {
		return domain.MyActivityStatistics{}, core_errors.ErrUnauthorized
	}
	if year < 1 || year > 9999 {
		return domain.MyActivityStatistics{}, fmt.Errorf("year must be between 1 and 9999: %w", core_errors.ErrInvalidRequest)
	}
	if month < 1 || month > 12 {
		return domain.MyActivityStatistics{}, fmt.Errorf("month must be between 1 and 12: %w", core_errors.ErrInvalidRequest)
	}
	statistics, err := s.activitiesRepository.MyStatistics(ctx, userID, year, month)
	if err != nil {
		return domain.MyActivityStatistics{}, fmt.Errorf("get personal activity statistics: %w", err)
	}
	return statistics, nil
}
