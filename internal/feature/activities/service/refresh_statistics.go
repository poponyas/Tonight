package activities_service

import (
	"context"
	"time"

	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	"go.uber.org/zap"
)

const statisticsRefreshRetryInterval = 5 * time.Minute

func (s *ActivitiesService) RunStatisticsRefresh(ctx context.Context, log *core_logger.Logger) {
	for {
		if ctx.Err() != nil {
			return
		}
		err := s.activitiesRepository.RefreshActivityStatistics(ctx)
		if ctx.Err() != nil {
			return
		}
		now := time.Now()
		nextRefresh := nextStatisticsRefresh(now)
		if err != nil {
			nextRefresh = now.Add(statisticsRefreshRetryInterval)
			log.Error("refresh activity statistics", zap.Error(err), zap.Time("retry_at", nextRefresh.UTC()))
		} else {
			log.Info("activity statistics refreshed", zap.Time("next_refresh_at", nextRefresh))
		}

		timer := time.NewTimer(time.Until(nextRefresh))
		select {
		case <-ctx.Done():
			timer.Stop()
			return
		case <-timer.C:
		}
	}
}

func nextStatisticsRefresh(now time.Time) time.Time {
	now = now.UTC()
	return time.Date(now.Year(), now.Month(), now.Day()+1, 0, 0, 0, 0, time.UTC)
}
