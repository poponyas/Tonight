package auth_repository

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) UpdateRegistrationAttempt(
	ctx context.Context,
	tokenHash string,
	check func(*RegistrationAttemptModel) error,
) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("begin registration verification: %w", err)
	}
	defer func() {
		rollbackCtx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = tx.Rollback(rollbackCtx)
	}()

	const selectQuery = `
		SELECT id, token_hash, email, password_hash, code_hash,
		       code_expires_at, last_code_sent_at, failed_code_attempts,
		       status, created_at, expires_at
		FROM registration_attempts
		WHERE token_hash = $1
		FOR UPDATE
	`

	rows, err := tx.Query(ctx, selectQuery, tokenHash)
	if err != nil {
		return fmt.Errorf("query registration attempt for update: %w", err)
	}
	attempt, err := pgx.CollectExactlyOneRow(rows, pgx.RowToStructByName[RegistrationAttemptModel])
	if errors.Is(err, pgx.ErrNoRows) {
		return core_errors.ErrNoRows
	}
	if err != nil {
		return fmt.Errorf("collect registration attempt for update: %w", err)
	}

	id := attempt.ID
	if err := check(&attempt); err != nil {
		return err
	}

	const updateQuery = `
		UPDATE registration_attempts
		SET status = $2, failed_code_attempts = $3
		WHERE id = $1
	`

	result, err := tx.Exec(ctx, updateQuery, id, attempt.Status, attempt.FailedCodeAttempts)
	if err != nil {
		return fmt.Errorf("update registration attempt: %w", err)
	}
	if result.RowsAffected() != 1 {
		return fmt.Errorf("update registration attempt: %w", core_errors.ErrNoRows)
	}
	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit registration verification: %w", err)
	}

	return nil
}
