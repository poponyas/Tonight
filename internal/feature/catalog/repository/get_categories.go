package catalog_repository

import (
	"context"
	"fmt"

	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *CatalogRepository) GetCategories(
	ctx context.Context,
) ([]domain.Category, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT id, name, is_active
	FROM categories
	WHERE is_active=true
	ORDER BY name, id
	`

	rows, err := r.pool.Pool.Query(ctx, query)
	if err != nil {
		return nil, fmt.Errorf("query categories: %w", err)
	}

	categoryModels, err := pgx.CollectRows(rows, pgx.RowToStructByName[CategoryModel])
	if err != nil {
		return nil, fmt.Errorf("collect categories: %w", err)
	}

	return categoryModelsToDomains(categoryModels), nil
}
