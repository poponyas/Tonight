package profile_repository

import core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"

type ProfileRepository struct {
	pool *core_postgres_pool.Pool
}

func NewProfileRepository(
	pool *core_postgres_pool.Pool,
) *ProfileRepository {
	return &ProfileRepository{
		pool: pool,
	}
}
