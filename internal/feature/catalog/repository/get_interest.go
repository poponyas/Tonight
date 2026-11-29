package catalog_repository

import (
	"context"
	"fmt"

	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *CatalogRepository) GetInterests(
	ctx context.Context,
	categoryID int64,
) ([]domain.Interest, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT i.id, i.category_id, i.name, i.is_active
	FROM interests AS i
	JOIN categories AS c ON c.id = i.category_id
	WHERE i.category_id = $1
	  AND i.is_active AND c.is_active
	ORDER BY i.name, i.id
	`

	rows, err := r.pool.Pool.Query(ctx, query, categoryID)
	if err != nil {
		return nil, fmt.Errorf("query interests: %w", err)
	}

	interestModels, err := pgx.CollectRows(rows, pgx.RowToStructByName[InterestModel])
	if err != nil {
		return nil, fmt.Errorf("collect interests: %w", err)
	}

	return interestModelsToDomains(interestModels), nil
}
