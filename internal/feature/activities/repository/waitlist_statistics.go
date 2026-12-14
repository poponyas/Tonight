package activities_repository

import (
	"context"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *ActivitiesRepository) WaitlistStatistics(
	ctx context.Context,
	dateFrom time.Time,
	dateTo time.Time,
	cityID *int64,
) ([]domain.WaitlistWeekStatistics, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	WITH waitlist_episodes AS (
		SELECT r.waitlisted_at, r.confirmed_at, r.state
		FROM registrations AS r
		JOIN activities AS a ON a.id = r.activity_id
		WHERE r.waitlisted_at >= $1 AND r.waitlisted_at < $2
		  AND (a.city_id = $3 OR $3 IS NULL)
	), weekly_totals AS (
		SELECT date_trunc('week', waitlisted_at AT TIME ZONE 'UTC') AS week_start,
		       COUNT(*) AS waitlisted_count,
		       COUNT(*) FILTER (WHERE confirmed_at IS NOT NULL) AS promoted_count,
		       COUNT(*) FILTER (
		           WHERE state = 'cancelled' AND confirmed_at IS NULL
		       ) AS cancelled_before_confirmation_count,
		       COUNT(*) FILTER (WHERE state = 'waitlisted') AS still_waiting_count,
		       ROUND(AVG(EXTRACT(EPOCH FROM confirmed_at - waitlisted_at)) FILTER (
		           WHERE confirmed_at IS NOT NULL
		       ), 2) AS avg_wait_seconds
		FROM waitlist_episodes
		GROUP BY week_start
	), calendar_weeks AS (
		SELECT week_start
		FROM generate_series(
			date_trunc('week', $1 AT TIME ZONE 'UTC'),
			date_trunc('week', ($2 - INTERVAL '1 microsecond') AT TIME ZONE 'UTC'),
			INTERVAL '1 week'
		) AS weeks(week_start)
	), weekly_statistics AS (
		SELECT weeks.week_start,
		       COALESCE(totals.waitlisted_count, 0) AS waitlisted_count,
		       COALESCE(totals.promoted_count, 0) AS promoted_count,
		       COALESCE(totals.cancelled_before_confirmation_count, 0) AS cancelled_before_confirmation_count,
		       COALESCE(totals.still_waiting_count, 0) AS still_waiting_count,
		       ROUND(100.0 * COALESCE(totals.promoted_count, 0) /
		           NULLIF(COALESCE(totals.waitlisted_count, 0), 0), 2) AS conversion_percent,
		       totals.avg_wait_seconds
		FROM calendar_weeks AS weeks
		LEFT JOIN weekly_totals AS totals ON totals.week_start = weeks.week_start
	)
	SELECT week_start, waitlisted_count, promoted_count,
	       cancelled_before_confirmation_count, still_waiting_count,
	       conversion_percent, avg_wait_seconds,
	       conversion_percent - LAG(conversion_percent) OVER (
	           ORDER BY week_start
	       ) AS conversion_change_pp
	FROM weekly_statistics
	ORDER BY week_start
	`
	rows, err := r.pool.Pool.Query(ctx, query, dateFrom, dateTo, cityID)
	if err != nil {
		return nil, fmt.Errorf("query waitlist statistics: %w", err)
	}
	statistics, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.WaitlistWeekStatistics, error) {
		var item domain.WaitlistWeekStatistics
		err := row.Scan(
			&item.WeekStart,
			&item.WaitlistedCount,
			&item.PromotedCount,
			&item.CancelledBeforeConfirmationCount,
			&item.StillWaitingCount,
			&item.ConversionPercent,
			&item.AvgWaitSeconds,
			&item.ConversionChangePP,
		)
		return item, err
	})
	if err != nil {
		return nil, fmt.Errorf("collect waitlist statistics: %w", err)
	}
	return statistics, nil
}
