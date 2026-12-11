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

func (r *AuthRepository) CompletePasswordReset(
	ctx context.Context,
	email string,
	update func(*PasswordResetAttemptModel) (string, error),
) error {
	if update == nil {
		return fmt.Errorf("password reset decision is required: %w", core_errors.ErrInvalidRequest)
	}
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()
	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("begin password reset completion: %w", err)
	}
	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer rollbackCancel()
		_ = tx.Rollback(rollbackCtx)
	}()

	const lockUserQuery = `
		SELECT id FROM users
		WHERE email=$1 AND deleted_at IS NULL
		FOR UPDATE
	`
	var userID uuid.UUID
	if err := tx.QueryRow(ctx, lockUserQuery, email).Scan(&userID); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrInvalidPasswordReset
		}
		return fmt.Errorf("lock resetting user: %w", err)
	}
	const attemptQuery = `
		SELECT id, user_id, code_hash, failed_code_attempts,
		       created_at, expires_at, last_code_sent_at, used_at
		FROM password_reset_attempts
		WHERE user_id=$1
		FOR UPDATE
	`
	var attempt PasswordResetAttemptModel
	if err := tx.QueryRow(ctx, attemptQuery, userID).Scan(
		&attempt.ID, &attempt.UserID, &attempt.CodeHash, &attempt.FailedCodeAttempts,
		&attempt.CreatedAt, &attempt.ExpiresAt, &attempt.LastCodeSentAt, &attempt.UsedAt,
	); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrInvalidPasswordReset
		}
		return fmt.Errorf("lock password reset attempt: %w", err)
	}
	attemptID := attempt.ID
	passwordHash, err := update(&attempt)
	if err != nil {
		return err
	}
	if passwordHash == "" && attempt.UsedAt != nil {
		return errors.New("password reset decision marked the code used without a password")
	}
	if passwordHash != "" {
		if attempt.UsedAt == nil {
			return errors.New("password reset decision did not mark the code used")
		}
		const passwordQuery = `
			UPDATE users SET password_hash=$2
			WHERE id=$1 AND deleted_at IS NULL
		`
		result, err := tx.Exec(ctx, passwordQuery, userID, passwordHash)
		if err != nil {
			return fmt.Errorf("replace user password: %w", err)
		}
		if result.RowsAffected() != 1 {
			return errors.New("locked password reset user is unavailable")
		}
		const revokeQuery = `
			UPDATE auth_sessions SET revoked_at=clock_timestamp()
			WHERE user_id=$1 AND revoked_at IS NULL
		`
		if _, err := tx.Exec(ctx, revokeQuery, userID); err != nil {
			return fmt.Errorf("revoke password reset sessions: %w", err)
		}
	}
	const updateAttemptQuery = `
		UPDATE password_reset_attempts
		SET failed_code_attempts=$2, used_at=$3
		WHERE id=$1
	`
	result, err := tx.Exec(ctx, updateAttemptQuery, attemptID, attempt.FailedCodeAttempts, attempt.UsedAt)
	if err != nil {
		return fmt.Errorf("update completed password reset attempt: %w", err)
	}
	if result.RowsAffected() != 1 {
		return errors.New("locked password reset attempt is unavailable")
	}
	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit password reset completion: %w", err)
	}
	return nil
}
