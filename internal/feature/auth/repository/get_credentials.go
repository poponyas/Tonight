package auth_repository

import (
	"context"
	"errors"
	"fmt"

	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) GetCredentials(ctx context.Context, email string) (domain.User, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT id, email, password_hash, role, created_at, deleted_at
	FROM users
	WHERE email=$1 AND deleted_at IS NULL;
	`

	rows, err := r.pool.Pool.Query(ctx, query, email)
	if err != nil {
		return domain.User{}, fmt.Errorf("query: %w", err)
	}

	userModel, err := pgx.CollectExactlyOneRow(rows, pgx.RowToAddrOfStructByName[UserModel])
	if errors.Is(err, pgx.ErrNoRows) {
		return domain.User{}, core_errors.ErrNoRows
	}
	if err != nil {
		return domain.User{}, fmt.Errorf("collect one row: %w", err)
	}

	return userModelToDomainUser(*userModel), nil
}
