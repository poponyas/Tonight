package auth_repository

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) RotateRefreshToken(
	ctx context.Context,
	refreshTokenHash string,
	rotate func(AuthSessionModel) (string, error),
) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("transaction init: %w", err)
	}

	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), time.Second*5)
		defer rollbackCancel()

		_ = tx.Rollback(rollbackCtx)
	}()

	var userID uuid.UUID
	if err := tx.QueryRow(ctx, `SELECT user_id FROM auth_sessions WHERE token_hash=$1`, refreshTokenHash).Scan(&userID); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrUnauthorized
		}
		return fmt.Errorf("find refresh session user: %w", err)
	}

	const queryUserDeleted = `
	SELECT deleted_at
	FROM users as u
	WHERE u.id=$1
    FOR SHARE;
	`

	var deletedAt *time.Time
	if err := tx.QueryRow(ctx, queryUserDeleted, userID).Scan(&deletedAt); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrUnauthorized
		}
		return fmt.Errorf("query user deletion state: %w", err)
	}

	if deletedAt != nil {
		return core_errors.ErrUnauthorized
	}

	const query = `
	SELECT id, user_id, token_hash, created_at, expires_at, revoked_at
	FROM auth_sessions
	WHERE token_hash=$1 AND user_id=$2
	FOR UPDATE;
	`
	rows, err := tx.Query(ctx, query, refreshTokenHash, userID)
	if err != nil {
		return fmt.Errorf("query refresh session: %w", err)
	}
	authSession, err := pgx.CollectExactlyOneRow(rows, pgx.RowToAddrOfStructByName[AuthSessionModel])
	if err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrUnauthorized
		}
		return fmt.Errorf("collect refresh session: %w", err)
	}

	if authSession.RevokedAt != nil || !time.Now().Before(authSession.ExpiresAt) {
		return core_errors.ErrUnauthorized
	}

	newTokenHash, err := rotate(*authSession)
	if err != nil {
		return err
	}

	const updateQuery = `
		UPDATE auth_sessions
		SET token_hash=$1
		WHERE id=$2 AND token_hash=$3
		  AND revoked_at IS NULL
		  AND expires_at > clock_timestamp()
	`
	result, err := tx.Exec(ctx, updateQuery, newTokenHash, authSession.SessionID, refreshTokenHash)
	if err != nil {
		return fmt.Errorf("replace refresh token hash: %w", err)
	}
	if result.RowsAffected() != 1 {
		return core_errors.ErrUnauthorized
	}
	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit refresh token rotation: %w", err)
	}
	return nil
}
