package auth_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) SentCodeSuccessfully(ctx context.Context, registrationID uuid.UUID) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	UPDATE registration_attempts
	SET last_code_sent_at=clock_timestamp()
	WHERE id=$1;
	`

	result, err := r.pool.Pool.Exec(ctx, query, registrationID)
	if err != nil {
		return fmt.Errorf("exec: %w", err)
	}
	if result.RowsAffected() == 0 {
		return fmt.Errorf("mark registration code sent: %w", core_errors.ErrNoRows)
	}

	return nil
}
