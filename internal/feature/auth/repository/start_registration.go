package auth_repository

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

type CreateRegistrationAttemptParams struct {
	Email         string
	PasswordHash  string
	TokenHash     string
	CodeHash      string
	ExpiresAt     time.Time
	CodeExpiresAt time.Time
}

func (r *AuthRepository) CreateRegistrationAttempt(
	ctx context.Context,
	params CreateRegistrationAttemptParams,
) (uuid.UUID, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return uuid.Nil, fmt.Errorf("begin registration attempt: %w", err)
	}
	defer tx.Rollback(ctx)

	if _, err := tx.Exec(ctx, `SELECT pg_advisory_xact_lock(hashtextextended($1, 0))`, params.Email); err != nil {
		return uuid.Nil, fmt.Errorf("lock registration email: %w", err)
	}

	const cooldownQuery = `
		SELECT EXISTS (
			SELECT 1
			FROM registration_attempts
			WHERE email = $1
			AND GREATEST(created_at, last_code_sent_at) > clock_timestamp() - INTERVAL '60 seconds'
		)
	`
	var tooSoon bool
	if err := tx.QueryRow(ctx, cooldownQuery, params.Email).Scan(&tooSoon); err != nil {
		return uuid.Nil, fmt.Errorf("check registration cooldown: %w", err)
	}
	if tooSoon {
		return uuid.Nil, core_errors.ErrCodeSendTooSoon
	}

	const query = `
        INSERT INTO registration_attempts (
            email,
            password_hash,
            token_hash,
            code_hash,
            expires_at,
            code_expires_at,
            created_at
        )
        VALUES ($1, $2, $3, $4, $5, $6, clock_timestamp())
        RETURNING id
    `

	var id uuid.UUID

	err = tx.QueryRow(
		ctx,
		query,
		params.Email,
		params.PasswordHash,
		params.TokenHash,
		params.CodeHash,
		params.ExpiresAt,
		params.CodeExpiresAt,
	).Scan(&id)
	if err != nil {
		return uuid.Nil, fmt.Errorf("create registration attempt: %w", err)
	}
	if err := tx.Commit(ctx); err != nil {
		return uuid.Nil, fmt.Errorf("commit registration attempt: %w", err)
	}

	return id, nil
}
