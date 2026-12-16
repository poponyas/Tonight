package auth_repository

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *AuthRepository) CompleteRegistration(
	ctx context.Context,
	params CompleteRegistrationParams,
) error {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("begin tx: %w", err)
	}
	defer func() {
		rollbackCtx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = tx.Rollback(rollbackCtx)
	}()

	var email string
	if err := tx.QueryRow(ctx, `SELECT email FROM registration_attempts WHERE token_hash=$1`, params.RegistrationTokenHash).Scan(&email); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrRegistrationNotFound
		}
		return fmt.Errorf("read completing registration email: %w", err)
	}

	const query = `
	SELECT id, token_hash, email, password_hash, code_hash,
	code_expires_at, last_code_sent_at, failed_code_attempts,
	status, created_at, expires_at
	FROM registration_attempts
	WHERE token_hash = $1
	FOR UPDATE;
	`

	rows, err := tx.Query(ctx, query, params.RegistrationTokenHash)
	if err != nil {
		return fmt.Errorf("query registration attempt by token hash: %w", err)
	}

	attempt, err := pgx.CollectExactlyOneRow(rows, pgx.RowToStructByName[RegistrationAttemptModel])
	if err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrRegistrationNotFound
		}
		return fmt.Errorf("collect registration attempt: %w", err)
	}

	if !time.Now().Before(attempt.ExpiresAt) {
		return core_errors.ErrRegistrationExpired
	}
	if attempt.Status == "completed" {
		return core_errors.ErrRegistrationCompleted
	}
	if attempt.Status != "verified" {
		return fmt.Errorf("registration email must be verified: %w", core_errors.ErrInvalidRequest)
	}

	if len(params.InterestIDs) > 0 {
		const interestsQuery = `
			SELECT i.id
			FROM interests AS i
			JOIN categories AS c ON c.id = i.category_id
			WHERE i.id = ANY($1::bigint[])
			  AND i.is_active AND c.is_active
			ORDER BY i.id
			FOR SHARE OF i, c
		`

		rows, err := tx.Query(ctx, interestsQuery, params.InterestIDs)
		if err != nil {
			return fmt.Errorf("query available interests: %w", err)
		}
		availableIDs, err := pgx.CollectRows(rows, pgx.RowTo[int64])
		if err != nil {
			return fmt.Errorf("collect available interests: %w", err)
		}
		if len(availableIDs) != len(params.InterestIDs) {
			return fmt.Errorf("selected interests or their categories are unavailable: %w", core_errors.ErrInvalidRequest)
		}
	}

	const usersInsertQuery = `
	INSERT INTO users(id, email, password_hash, created_at, role)
	VALUES($1, $2, $3, $4, 'user');
	`

	_, err = tx.Exec(ctx, usersInsertQuery, params.UserID, attempt.Email, attempt.PasswordHash, time.Now())
	if err != nil {
		var pgErr *pgconn.PgError
		if errors.As(err, &pgErr) && pgErr.Code == "23505" && pgErr.ConstraintName == "users_email_key" {
			return core_errors.ErrEmailExists
		}
		return fmt.Errorf("insert user: %w", err)
	}

	const profilesInsertQuery = `
	INSERT INTO profiles(user_id, display_name, city_id, bio, updated_at)
	VALUES($1, $2, $3, $4, $5);
	`

	cmd, err := tx.Exec(ctx, profilesInsertQuery, params.UserID, params.DisplayName, params.CityID, params.Bio, time.Now())
	if err != nil {
		var pgErr *pgconn.PgError
		if errors.As(err, &pgErr) && pgErr.Code == "23503" && pgErr.ConstraintName == "profiles_city_id_fkey" {
			return core_errors.ErrInvalidCity
		}
		return fmt.Errorf("insert profile: %w", err)
	}

	if cmd.RowsAffected() == 0 {
		return fmt.Errorf("no rows: %w", core_errors.ErrNoRows)
	}

	const userInterest = `
	INSERT INTO user_interests(user_id, interest_id, created_at)
	VALUES($1, $2, $3);
	`
	for i := 0; i < len(params.InterestIDs); i++ {
		cmd, err = tx.Exec(ctx, userInterest, params.UserID, params.InterestIDs[i], time.Now())
		if err != nil {
			return fmt.Errorf("exec: %w", err)
		}

		if cmd.RowsAffected() == 0 {
			return fmt.Errorf("no rows: %w", core_errors.ErrNoRows)
		}
	}

	const sessionInsertQuery = `
	INSERT INTO auth_sessions(id, user_id, token_hash, created_at, expires_at)
	VALUES ($1, $2, $3, $4, $5);
	`

	now := time.Now().UTC()
	if !now.Before(params.RefreshTokenExpiresAt) {
		return errors.New("refresh session expiry must be in the future")
	}
	_, err = tx.Exec(ctx, sessionInsertQuery, params.SessionID, params.UserID, params.RefreshTokenHash, now, params.RefreshTokenExpiresAt)
	if err != nil {
		return fmt.Errorf("insert refresh session: %w", err)
	}

	const completeAttemptQuery = `
	UPDATE registration_attempts
	SET status = 'completed'
	WHERE id = $1 AND status = 'verified';
	`

	cmd, err = tx.Exec(ctx, completeAttemptQuery, attempt.ID)
	if err != nil {
		return fmt.Errorf("mark registration completed: %w", err)
	}
	if cmd.RowsAffected() != 1 {
		return errors.New("registration attempt was not marked completed")
	}

	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit registration attempt: %w", err)
	}

	return nil
}
