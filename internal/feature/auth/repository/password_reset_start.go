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

type CreatePasswordResetAttemptParams struct {
	UserID    uuid.UUID
	Email     string
	CodeHash  string
	ExpiresAt time.Time
}

func (r *AuthRepository) CreatePasswordResetAttempt(
	ctx context.Context,
	params CreatePasswordResetAttemptParams,
) (uuid.UUID, bool, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()
	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return uuid.Nil, false, fmt.Errorf("begin password reset request: %w", err)
	}
	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer rollbackCancel()
		_ = tx.Rollback(rollbackCtx)
	}()

	const lockUserQuery = `
		SELECT id FROM users
		WHERE id=$1 AND email=$2 AND deleted_at IS NULL
		FOR UPDATE
	`
	var lockedID uuid.UUID
	if err := tx.QueryRow(ctx, lockUserQuery, params.UserID, params.Email).Scan(&lockedID); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return uuid.Nil, false, nil
		}
		return uuid.Nil, false, fmt.Errorf("lock password reset user: %w", err)
	}
	const cooldownQuery = `
		SELECT EXISTS (
			SELECT 1 FROM password_reset_attempts
			WHERE user_id=$1
			  AND GREATEST(created_at, last_code_sent_at) > clock_timestamp() - INTERVAL '60 seconds'
		)
	`
	var tooSoon bool
	if err := tx.QueryRow(ctx, cooldownQuery, params.UserID).Scan(&tooSoon); err != nil {
		return uuid.Nil, false, fmt.Errorf("check password reset cooldown: %w", err)
	}
	if tooSoon {
		return uuid.Nil, false, nil
	}
	const upsertQuery = `
		INSERT INTO password_reset_attempts (user_id, code_hash, expires_at, created_at)
		VALUES ($1, $2, $3, clock_timestamp())
		ON CONFLICT (user_id) DO UPDATE
		SET id=gen_random_uuid(), code_hash=$2, expires_at=$3,
		    created_at=clock_timestamp(), failed_code_attempts=0,
		    last_code_sent_at=NULL, used_at=NULL
		RETURNING id
	`
	var attemptID uuid.UUID
	if err := tx.QueryRow(ctx, upsertQuery, params.UserID, params.CodeHash, params.ExpiresAt).Scan(&attemptID); err != nil {
		return uuid.Nil, false, fmt.Errorf("save password reset attempt: %w", err)
	}
	if err := tx.Commit(ctx); err != nil {
		return uuid.Nil, false, fmt.Errorf("commit password reset request: %w", err)
	}
	return attemptID, true, nil
}

func (r *AuthRepository) MarkPasswordResetCodeSent(ctx context.Context, attemptID uuid.UUID) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()
	const query = `
		UPDATE password_reset_attempts
		SET last_code_sent_at=clock_timestamp()
		WHERE id=$1
	`
	result, err := r.pool.Pool.Exec(ctx, query, attemptID)
	if err != nil {
		return fmt.Errorf("mark password reset code sent: %w", err)
	}
	if result.RowsAffected() == 0 {
		return core_errors.ErrNoRows
	}
	return nil
}
