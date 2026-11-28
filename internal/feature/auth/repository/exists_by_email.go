package auth_repository

import (
	"context"
	"fmt"
)

func (r *AuthRepository) ExistsByEmail(
	ctx context.Context,
	email string,
) (bool, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT EXISTS (
	SELECT 1
	FROM users
	WHERE email=$1 AND deleted_at IS NULL
	);
	`
	var emailIsExists bool
	if err := r.pool.Pool.QueryRow(ctx, query, email).Scan(&emailIsExists); err != nil {
		return false, fmt.Errorf("query row scan: %w", err)
	}

	return emailIsExists, nil
}
