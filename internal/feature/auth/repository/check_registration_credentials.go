package auth_repository

import (
	"context"
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) CheckRegistrationCredentials(
	ctx context.Context,
	registrationID uuid.UUID,
) (RegistrationAttemptModel, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT id, token_hash, email, password_hash, code_hash,
	code_expires_at, last_code_sent_at, failed_code_attempts,
	status, created_at, expires_at
	FROM registration_attempts
	WHERE id=$1;
	`

	rows, err := r.pool.Pool.Query(ctx, query, registrationID)
	if err != nil {
		return RegistrationAttemptModel{}, fmt.Errorf("query: %w", err)
	}

	attempt, err := pgx.CollectExactlyOneRow(rows, pgx.RowToAddrOfStructByName[RegistrationAttemptModel])
	if err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return RegistrationAttemptModel{}, fmt.Errorf("registration attempt: %w", core_errors.ErrNoRows)
		}
		return RegistrationAttemptModel{}, fmt.Errorf("collect rows: %w", err)
	}

	return *attempt, nil
}
