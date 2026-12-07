package activities_repository

import core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"

type ActivitiesRepository struct {
	pool *core_postgres_pool.Pool
}

func NewActivitiesRepository(
	pool *core_postgres_pool.Pool,
) *ActivitiesRepository {
	return &ActivitiesRepository{
		pool: pool,
	}
}
