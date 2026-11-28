package auth_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) Logout(
	ctx context.Context,
	userID uuid.UUID,
	sessionID uuid.UUID,
) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	UPDATE auth_sessions
	SET revoked_at=clock_timestamp()
	WHERE id=$1 AND user_id=$2
	  AND revoked_at IS NULL
	  AND expires_at > clock_timestamp();
	`

	cmd, err := r.pool.Pool.Exec(ctx, query, sessionID, userID)
	if err != nil {
		return fmt.Errorf("exec: %w", err)
	}

	if cmd.RowsAffected() != 1 {
		return core_errors.ErrUnauthorized
	}

	return nil
}
