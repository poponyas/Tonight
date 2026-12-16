package activities_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *ActivitiesRepository) MyStatistics(
	ctx context.Context,
	userID uuid.UUID,
	year int64,
	month int64,
) (domain.MyActivityStatistics, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	WITH user_registrations_in_month AS (
		SELECT DISTINCT ON (r.activity_id)
		       r.*, a.starts_at,
		       COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours') AS ends_at,
		       a.cancelled_at AS activity_cancelled_at
		FROM registrations AS r
		JOIN activities AS a ON r.activity_id = a.id
		WHERE r.user_id = $1
		  AND EXTRACT(YEAR FROM a.starts_at AT TIME ZONE 'UTC') = $2
		  AND EXTRACT(MONTH FROM a.starts_at AT TIME ZONE 'UTC') = $3
		ORDER BY r.activity_id ASC, r.id DESC
	)
	SELECT COUNT(*) FILTER (
	           WHERE ur.activity_cancelled_at IS NULL
	             AND ur.state = 'confirmed'
	             AND ur.ends_at <= statement_timestamp()
	       ) AS completed_count,
	       COUNT(*) FILTER (
	           WHERE ur.activity_cancelled_at IS NOT NULL
	              OR (ur.state = 'cancelled' AND ur.confirmed_at IS NOT NULL)
	       ) AS cancelled_count,
	       COUNT(*) FILTER (
	           WHERE ur.activity_cancelled_at IS NULL
	             AND ur.confirmed_at IS NULL
	             AND ur.waitlisted_at IS NOT NULL
	             AND (
	                 ur.state = 'cancelled'
	                 OR (ur.state = 'waitlisted' AND ur.starts_at <= statement_timestamp())
	             )
	       ) AS not_admitted_count
	FROM user_registrations_in_month AS ur
	`
	statistics := domain.MyActivityStatistics{Year: year, Month: month}
	if err := r.pool.Pool.QueryRow(ctx, query, userID, year, month).Scan(
		&statistics.CompletedCount,
		&statistics.CancelledCount,
		&statistics.NotAdmittedCount,
	); err != nil {
		return domain.MyActivityStatistics{}, fmt.Errorf("query personal activity statistics: %w", err)
	}
	return statistics, nil
}
