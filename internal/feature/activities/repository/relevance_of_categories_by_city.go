package activities_repository

import (
	"context"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *ActivitiesRepository) RelevanceOfCategoriesByCity(
	ctx context.Context,
	dateFrom time.Time,
	dateTo time.Time,
	cityID *int64,
	minActivities int64,
) ([]domain.CategoryCityStatistics, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
		WITH category_totals AS (
			SELECT city_id, category_id,
			       SUM(activities_count) AS activities_count,
			       SUM(total_capacity) AS total_capacity,
			       SUM(confirmed_count) AS confirmed_count,
			       SUM(waitlisted_count) AS waitlisted_count
			FROM daily_activity_stats
			WHERE activity_date >= $1
			  AND activity_date < $2
			  AND (city_id = $3 OR $3 IS NULL)
			GROUP BY city_id, category_id
			HAVING SUM(activities_count) >= $4
		), category_statistics AS (
			SELECT city_id, category_id,
			       activities_count, total_capacity, confirmed_count, waitlisted_count,
			       ROUND(100.0 * confirmed_count / NULLIF(total_capacity, 0), 2) AS occupancy_percent
			FROM category_totals
		)
		SELECT statistics.city_id, c.name AS city_name,
		       statistics.category_id, ca.name AS category_name,
		       statistics.activities_count, statistics.total_capacity,
		       statistics.confirmed_count, statistics.waitlisted_count,
		       statistics.occupancy_percent,
		       DENSE_RANK() OVER (
			   PARTITION BY statistics.city_id
			   ORDER BY statistics.occupancy_percent DESC
		       ) AS rank
		FROM category_statistics AS statistics
		JOIN cities AS c ON c.id = statistics.city_id
		JOIN categories AS ca ON ca.id = statistics.category_id
		ORDER BY c.name, statistics.city_id, rank, statistics.category_id
	`

	rows, err := r.pool.Pool.Query(ctx, query, dateFrom, dateTo, cityID, minActivities)
	if err != nil {
		return nil, fmt.Errorf("query category statistics by city: %w", err)
	}
	statistics, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.CategoryCityStatistics, error) {
		var item domain.CategoryCityStatistics
		err := row.Scan(
			&item.CityID,
			&item.CityName,
			&item.CategoryID,
			&item.CategoryName,
			&item.ActivitiesCount,
			&item.TotalCapacity,
			&item.ConfirmedCount,
			&item.WaitlistedCount,
			&item.OccupancyPercent,
			&item.Rank,
		)
		return item, err
	})
	if err != nil {
		return nil, fmt.Errorf("collect category statistics by city: %w", err)
	}
	return statistics, nil
}
