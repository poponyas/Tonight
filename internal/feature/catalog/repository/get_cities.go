package catalog_repository

import (
	"context"
	"fmt"

	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *CatalogRepository) GetCities(
	ctx context.Context,
	search string,
	limit int,
	offset int,
) ([]domain.City, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT id, name, region_name, time_zone
	FROM cities
	WHERE name ILIKE ($1 || '%')
	ORDER BY name, region_name, id
	LIMIT $2
	OFFSET $3;
	`

	rows, err := r.pool.Pool.Query(ctx, query, search, limit, offset)
	if err != nil {
		return nil, fmt.Errorf("query row: %w", err)
	}

	cityModels, err := pgx.CollectRows(
		rows,
		pgx.RowToStructByName[CityModel],
	)
	if err != nil {
		return nil, fmt.Errorf("collect cities: %w", err)
	}

	return cityModelsToDomains(cityModels), nil
}
