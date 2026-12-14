package activities_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *ActivitiesRepository) GetFutureActivities(
	ctx context.Context,
	userID uuid.UUID,
	query domain.FutureActivitiesQuery,
) ([]domain.ActivityListItem, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const statement = `SELECT ` + activityListColumns + `
		` + activityListJoins + `
		WHERE a.city_id = $1
		  AND a.cancelled_at IS NULL
		  AND a.starts_at > statement_timestamp()
		  AND a.starts_at >= $2
		  AND (a.starts_at < $3 OR $3 IS NULL)
		  AND a.capacity > COALESCE(av.confirmed_count, 0)
		  AND NOT EXISTS (
			SELECT 1 FROM registrations AS own_registration
			WHERE own_registration.activity_id = a.id
			  AND own_registration.user_id = $4
			  AND own_registration.state IN ('confirmed', 'waitlisted')
		  )
		  AND NOT EXISTS (
			SELECT 1 FROM registrations AS waiting
			WHERE waiting.activity_id = a.id AND waiting.state = 'waitlisted'
		  )
		  AND NOT EXISTS (
			SELECT 1
			FROM registrations AS participation
			JOIN activities AS scheduled ON scheduled.id = participation.activity_id
			WHERE participation.user_id = $4
			  AND participation.state IN ('confirmed', 'waitlisted')
			  AND scheduled.cancelled_at IS NULL
			  AND a.starts_at <= COALESCE(scheduled.ends_at, scheduled.starts_at + INTERVAL '2 hours')
			  AND scheduled.starts_at <= COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours')
		  )
		ORDER BY a.starts_at, a.id
		LIMIT $5 OFFSET $6
	`

	rows, err := r.pool.Pool.Query(ctx, statement,
		query.CityID,
		query.TimeFrom,
		query.TimeTo,
		userID,
		query.Limit,
		query.Offset,
	)
	if err != nil {
		return nil, fmt.Errorf("query available future activities: %w", err)
	}
	items, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityListItem, error) {
		var item domain.ActivityListItem
		err := scanActivityListItem(row, &item)
		return item, err
	})
	if err != nil {
		return nil, fmt.Errorf("collect available future activities: %w", err)
	}
	return items, nil
}
