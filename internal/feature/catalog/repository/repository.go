package catalog_repository

import core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"

type CatalogRepository struct {
	pool *core_postgres_pool.Pool
}

func NewCatalogRepository(
	pool *core_postgres_pool.Pool,
) *CatalogRepository {
	return &CatalogRepository{
		pool: pool,
	}
}
