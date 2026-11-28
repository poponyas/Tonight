package auth_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
)

func (r *AuthRepository) IsSessionActive(ctx context.Context, userID, sessionID uuid.UUID) (bool, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
    SELECT EXISTS (
        SELECT 1
        FROM auth_sessions AS s
        JOIN users AS u ON u.id = s.user_id
        WHERE s.id = $1
          AND s.user_id = $2
          AND s.revoked_at IS NULL
          AND s.expires_at > clock_timestamp()
          AND u.deleted_at IS NULL
    );
    `
	var active bool
	if err := r.pool.Pool.QueryRow(ctx, query, sessionID, userID).Scan(&active); err != nil {
		return false, fmt.Errorf("query active auth session: %w", err)
	}
	return active, nil
}
