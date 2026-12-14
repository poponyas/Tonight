package activities_repository

import (
	"context"
	"fmt"
)

func (r *ActivitiesRepository) RefreshActivityStatistics(ctx context.Context) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()
	if _, err := r.pool.Pool.Exec(ctx, `CALL refresh_daily_activity_stats()`); err != nil {
		return fmt.Errorf("refresh daily activity statistics: %w", err)
	}
	return nil
}
