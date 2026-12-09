package activities_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *ActivitiesRepository) GetMyActivities(
	ctx context.Context,
	userID uuid.UUID,
	query domain.MyActivitiesQuery,
) ([]domain.ActivityListItem, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	switch query.Scope {
	case "organized", "confirmed", "waitlisted", "history":
	default:
		return nil, fmt.Errorf("unsupported personal activity scope: %w", core_errors.ErrInvalidRequest)
	}

	const statement = `
		SELECT a.id, a.title, c.id, c.name, ca.id, ca.name,
		       a.starts_at, COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours'),
		       a.capacity, COALESCE(av.confirmed_count, 0),
		       a.capacity - COALESCE(av.confirmed_count, 0) AS available_places
		FROM activities AS a
		JOIN cities AS c ON c.id = a.city_id
		JOIN categories AS ca ON ca.id = a.category_id
		LEFT JOIN activity_availability AS av ON av.activity_id = a.id
		WHERE (
			$2 = 'organized'
			AND a.organizer_id = $1
			AND a.cancelled_at IS NULL
			AND COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours') > statement_timestamp()
		) OR (
			$2 IN ('confirmed', 'waitlisted')
			AND a.cancelled_at IS NULL
			AND COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours') > statement_timestamp()
			AND EXISTS (
				SELECT 1 FROM registrations AS r
				WHERE r.activity_id = a.id AND r.user_id = $1 AND r.state = $2
			)
		) OR (
			$2 = 'history'
			AND (
				a.organizer_id = $1
				OR EXISTS (
					SELECT 1 FROM registrations AS r
					WHERE r.activity_id = a.id AND r.user_id = $1
				)
			)
			AND (
				a.cancelled_at IS NOT NULL
				OR COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours') <= statement_timestamp()
				OR EXISTS (
					SELECT 1 FROM registrations AS r
					WHERE r.activity_id = a.id AND r.user_id = $1 AND r.state = 'cancelled'
				)
			)
		)
		ORDER BY
			CASE WHEN $2 = 'history' THEN a.starts_at END DESC,
			CASE WHEN $2 <> 'history' THEN a.starts_at END ASC,
			a.id ASC
		LIMIT $3 OFFSET $4
	`

	rows, err := r.pool.Pool.Query(ctx, statement, userID, query.Scope, query.Limit, query.Offset)
	if err != nil {
		return nil, fmt.Errorf("query personal activities: %w", err)
	}
	items, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityListItem, error) {
		var item domain.ActivityListItem
		err := row.Scan(
			&item.ID,
			&item.Title,
			&item.CityID,
			&item.CityName,
			&item.CategoryID,
			&item.CategoryName,
			&item.StartsAt,
			&item.EndsAt,
			&item.Capacity,
			&item.ConfirmedCount,
			&item.AvailablePlaces,
		)
		return item, err
	})
	if err != nil {
		return nil, fmt.Errorf("collect personal activities: %w", err)
	}
	return items, nil
}
