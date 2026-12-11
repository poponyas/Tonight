package activities_repository

import (
	"context"
	"fmt"
	"strings"

	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

const activityListColumns = `a.id, a.title, c.id, c.name, ca.id, ca.name,
		       a.starts_at, COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours'),
		       a.capacity, COALESCE(av.confirmed_count, 0),
		       a.capacity - COALESCE(av.confirmed_count, 0) AS available_places`

const activityListJoins = `FROM activities AS a
		JOIN cities AS c ON c.id = a.city_id
		JOIN categories AS ca ON ca.id = a.category_id
		LEFT JOIN activity_availability AS av ON av.activity_id = a.id`

func (r *ActivitiesRepository) GetActivities(
	ctx context.Context,
	query domain.ActivitiesQuery,
) ([]domain.ActivityListItem, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	if query.Sort != "starts_at" && query.Sort != "created_at" {
		return nil, fmt.Errorf("unsupported activity sort: %w", core_errors.ErrInvalidRequest)
	}

	search := ""
	if query.Search != "" {
		search = strings.NewReplacer(`\`, `\\`, `%`, `\%`, `_`, `\_`).Replace(query.Search)
		search = "%" + search + "%"
	}

	const statement = `SELECT ` + activityListColumns + `
        ` + activityListJoins + `
        WHERE a.cancelled_at IS NULL
		  AND a.starts_at > statement_timestamp()
		  AND (a.city_id = $1 OR $1 IS NULL)
		  AND (a.category_id = $2 OR $2 IS NULL)
		  AND (EXISTS (
			SELECT 1 FROM activity_interests AS ai
			WHERE ai.activity_id = a.id AND ai.interest_id = $3
		  ) OR $3 IS NULL)
		  AND ($4 = '' OR a.title ILIKE $4)
		  AND (a.starts_at >= $5 OR $5 IS NULL)
		  AND (a.starts_at < $6 OR $6 IS NULL)
		ORDER BY
			CASE WHEN $7 = 'starts_at' THEN a.starts_at END ASC,
			CASE WHEN $7 = 'created_at' THEN a.created_at END DESC,
			a.id ASC
		LIMIT $8 OFFSET $9
	`

	rows, err := r.pool.Pool.Query(ctx, statement,
		query.CityID,
		query.CategoryID,
		query.InterestID,
		search,
		query.StartsFrom,
		query.StartsTo,
		query.Sort,
		query.Limit,
		query.Offset,
	)
	if err != nil {
		return nil, fmt.Errorf("query activities: %w", err)
	}
	items, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityListItem, error) {
		var item domain.ActivityListItem
		err := scanActivityListItem(row, &item)
		return item, err
	})
	if err != nil {
		return nil, fmt.Errorf("collect activities: %w", err)
	}

	return items, nil
}

func scanActivityListItem(row pgx.CollectableRow, item *domain.ActivityListItem, extra ...any) error {
	destinations := []any{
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
	}
	return row.Scan(append(destinations, extra...)...)
}
