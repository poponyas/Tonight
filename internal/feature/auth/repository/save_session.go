package auth_repository

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
)

func (r *AuthRepository) SaveSession(
	ctx context.Context,
	sessionID, userID uuid.UUID,
	refreshTokenHash string,
	createdAt,
	expiresAt time.Time,
) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	INSERT INTO auth_sessions(id, user_id, token_hash, created_at, expires_at)
	VALUES($1, $2, $3, $4, $5);
	`

	cmd, err := r.pool.Pool.Exec(ctx, query, sessionID, userID, refreshTokenHash, createdAt, expiresAt)
	if err != nil {
		return fmt.Errorf("exec: %w", err)
	}

	if cmd.RowsAffected() == 0 {
		return fmt.Errorf("rows affected")
	}

	return nil
}
