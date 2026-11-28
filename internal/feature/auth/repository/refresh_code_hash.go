package auth_repository

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) RefreshCodeHash(
	ctx context.Context,
	tokenHash string,
	update func(*RegistrationAttemptModel) error,
) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("begin registration code refresh: %w", err)
	}
	defer func() {
		rollbackCtx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = tx.Rollback(rollbackCtx)
	}()

	var email string
	err = tx.QueryRow(ctx, `SELECT email FROM registration_attempts WHERE token_hash=$1`, tokenHash).Scan(&email)
	if errors.Is(err, pgx.ErrNoRows) {
		return core_errors.ErrNoRows
	}
	if err != nil {
		return fmt.Errorf("query registration email: %w", err)
	}
	if _, err := tx.Exec(ctx, `SELECT pg_advisory_xact_lock(hashtextextended($1, 0))`, email); err != nil {
		return fmt.Errorf("lock registration email: %w", err)
	}

	const selectQuery = `
        SELECT id, token_hash, email, password_hash, code_hash,
               code_expires_at, last_code_sent_at, failed_code_attempts,
               status, created_at, expires_at
        FROM registration_attempts
        WHERE token_hash=$1
        FOR UPDATE
    `
	rows, err := tx.Query(ctx, selectQuery, tokenHash)
	if err != nil {
		return fmt.Errorf("query registration attempt for code refresh: %w", err)
	}
	attempt, err := pgx.CollectExactlyOneRow(rows, pgx.RowToStructByName[RegistrationAttemptModel])
	if errors.Is(err, pgx.ErrNoRows) {
		return core_errors.ErrNoRows
	}
	if err != nil {
		return fmt.Errorf("collect registration attempt for code refresh: %w", err)
	}
	if err := update(&attempt); err != nil {
		return err
	}

	const cooldownQuery = `
        SELECT EXISTS (
            SELECT 1
            FROM registration_attempts
            WHERE email=$1
              AND GREATEST(created_at, last_code_sent_at) > clock_timestamp() - INTERVAL '60 seconds'
        )
    `
	var tooSoon bool
	if err := tx.QueryRow(ctx, cooldownQuery, email).Scan(&tooSoon); err != nil {
		return fmt.Errorf("check registration code cooldown: %w", err)
	}
	if tooSoon {
		return core_errors.ErrCodeSendTooSoon
	}

	const updateQuery = `
        UPDATE registration_attempts
        SET code_hash=$2, code_expires_at=$3, failed_code_attempts=$4,
            last_code_sent_at=clock_timestamp()
        WHERE id=$1
    `
	result, err := tx.Exec(ctx, updateQuery, attempt.ID, attempt.CodeHash, attempt.CodeExpiresAt, attempt.FailedCodeAttempts)
	if err != nil {
		return fmt.Errorf("update registration code: %w", err)
	}
	if result.RowsAffected() != 1 {
		return core_errors.ErrNoRows
	}
	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit registration code refresh: %w", err)
	}
	return nil
}
