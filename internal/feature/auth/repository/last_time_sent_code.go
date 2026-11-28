package auth_repository

import (
	"context"
	"fmt"
	"time"
)

func (r *AuthRepository) CheckLastTimeSentCode(
	ctx context.Context,
	email string,
) (*time.Time, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT MAX(last_code_sent_at)
	FROM registration_attempts
	WHERE email = $1;
	`

	var lastCodeSent *time.Time
	if err := r.pool.Pool.QueryRow(ctx, query, email).Scan(&lastCodeSent); err != nil {
		return nil, fmt.Errorf("get last registration code sent time: %w", err)
	}

	return lastCodeSent, nil
}
