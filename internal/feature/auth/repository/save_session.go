package auth_repository

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) SaveSession(
	ctx context.Context,
	sessionID, userID uuid.UUID,
	refreshTokenHash, expectedPasswordHash string,
	createdAt,
	expiresAt time.Time,
) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	WITH active_user AS (
		SELECT id FROM users
		WHERE id=$2 AND deleted_at IS NULL AND password_hash=$6
		FOR SHARE
	)
	INSERT INTO auth_sessions(id, user_id, token_hash, created_at, expires_at)
	SELECT $1, id, $3, $4, $5 FROM active_user;
	`

	cmd, err := r.pool.Pool.Exec(ctx, query, sessionID, userID, refreshTokenHash, createdAt, expiresAt, expectedPasswordHash)
	if err != nil {
		return fmt.Errorf("exec: %w", err)
	}

	if cmd.RowsAffected() == 0 {
		return core_errors.ErrUnauthorized
	}

	return nil
}
