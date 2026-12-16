package activity_chat_repository

import core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"

type ActivityChatRepository struct {
	pool *core_postgres_pool.Pool
}

func NewActivityChatRepository(
	pool *core_postgres_pool.Pool,
) *ActivityChatRepository {
	return &ActivityChatRepository{
		pool: pool,
	}
}
