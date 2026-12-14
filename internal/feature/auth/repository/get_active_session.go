package auth_repository

import (
	"context"
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) GetActiveSession(ctx context.Context, userID, sessionID uuid.UUID) (domain.AuthSession, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
		SELECT s.user_id, s.id, u.role
		FROM auth_sessions AS s
		JOIN users AS u ON u.id = s.user_id
		WHERE s.id = $1
		  AND s.user_id = $2
		  AND s.revoked_at IS NULL
		  AND s.expires_at > clock_timestamp()
		  AND u.deleted_at IS NULL
	`
	var session domain.AuthSession
	if err := r.pool.Pool.QueryRow(ctx, query, sessionID, userID).Scan(
		&session.UserID,
		&session.SessionID,
		&session.Role,
	); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return domain.AuthSession{}, core_errors.ErrUnauthorized
		}
		return domain.AuthSession{}, fmt.Errorf("query active auth session: %w", err)
	}
	return session, nil
}
