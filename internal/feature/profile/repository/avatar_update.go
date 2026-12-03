package profile_repository

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *ProfileRepository) UpdateAvatar(
	ctx context.Context,
	userID uuid.UUID,
	newAvatarObjectKey *string,
) (*string, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.Begin(ctx)
	if err != nil {
		return nil, fmt.Errorf("begin transaction: %w", err)
	}

	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), time.Second*5)
		defer rollbackCancel()

		_ = tx.Rollback(rollbackCtx)
	}()

	const lockedQuery = `
	SELECT avatar_object_key FROM profiles
	WHERE user_id=$1
	FOR UPDATE;
	`

	var oldAvatarObjectKey *string
	if err := tx.QueryRow(ctx, lockedQuery, userID).Scan(
		&oldAvatarObjectKey,
	); err != nil {
		return nil, fmt.Errorf("lock profile avatar: %w", err)
	}

	const updateQuery = `
	UPDATE profiles
	SET avatar_object_key=$2, updated_at=clock_timestamp()
	WHERE user_id=$1
	`

	if _, err := tx.Exec(ctx, updateQuery, userID, newAvatarObjectKey); err != nil {
		return nil, fmt.Errorf("update profile avatar: %w", err)
	}

	if err := tx.Commit(ctx); err != nil {
		if !errors.Is(err, pgx.ErrTxCommitRollback) {
			return nil, fmt.Errorf("commit profile avatar: %w", errors.Join(core_errors.ErrTransactionOutcomeUnknown, err))
		}
		return nil, fmt.Errorf("commit profile avatar: %w", err)
	}

	return oldAvatarObjectKey, nil
}
