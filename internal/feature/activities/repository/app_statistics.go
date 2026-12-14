package activities_repository

import (
	"context"
	"fmt"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *ActivitiesRepository) AppStatistics(
	ctx context.Context,
	dateFrom time.Time,
	dateTo time.Time,
) (domain.AppStatistics, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	WITH new_users AS (
		SELECT id
		FROM users
		WHERE created_at >= $1 AND created_at < $2
	), deleted_users AS (
		SELECT id
		FROM users
		WHERE deleted_at >= $1 AND deleted_at < $2
	), created_activities AS (
		SELECT a.id, a.starts_at,
		       COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours') AS ends_at,
		       a.cancelled_at
		FROM activities AS a
		WHERE a.created_at >= $1 AND a.created_at < $2
	), completed_activities AS (
		SELECT ca.id
		FROM created_activities AS ca
		WHERE ca.cancelled_at IS NULL AND ca.ends_at <= statement_timestamp()
	), cancelled_activities AS (
		SELECT ca.id
		FROM created_activities AS ca
		WHERE ca.cancelled_at IS NOT NULL
	), planned_activities AS (
		SELECT ca.id
		FROM created_activities AS ca
		WHERE ca.cancelled_at IS NULL AND ca.starts_at > statement_timestamp()
	), ongoing_activities AS (
		SELECT ca.id
		FROM created_activities AS ca
		WHERE ca.cancelled_at IS NULL
		  AND ca.starts_at <= statement_timestamp()
		  AND ca.ends_at > statement_timestamp()
	)
	SELECT (SELECT COUNT(*) FROM new_users) AS new_users_count,
	       (SELECT COUNT(*) FROM deleted_users) AS deleted_users_count,
	       (SELECT COUNT(*) FROM created_activities) AS created_activities_count,
	       (SELECT COUNT(*) FROM completed_activities) AS completed_count,
	       (SELECT COUNT(*) FROM cancelled_activities) AS cancelled_count,
	       (SELECT COUNT(*) FROM planned_activities) AS planned_count,
	       (SELECT COUNT(*) FROM ongoing_activities) AS ongoing_count
	`
	var statistics domain.AppStatistics
	if err := r.pool.Pool.QueryRow(ctx, query, dateFrom, dateTo).Scan(
		&statistics.NewUsersCount,
		&statistics.DeletedUsersCount,
		&statistics.CreatedActivitiesCount,
		&statistics.CompletedCount,
		&statistics.CancelledCount,
		&statistics.PlannedCount,
		&statistics.OngoingCount,
	); err != nil {
		return domain.AppStatistics{}, fmt.Errorf("query application statistics: %w", err)
	}
	return statistics, nil
}
