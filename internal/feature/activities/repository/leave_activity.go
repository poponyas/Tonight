package activities_repository

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"
)

func (r *ActivitiesRepository) LeaveActivity(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
	decide func(domain.LeaveActivityData) (bool, error),
) error {
	if decide == nil {
		return fmt.Errorf("leave decision is required: %w", core_errors.ErrInvalidRequest)
	}

	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("begin activity leave: %w", err)
	}
	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer rollbackCancel()
		_ = tx.Rollback(rollbackCtx)
	}()
	if err := core_postgres_pool.SetAuditActor(ctx, tx, userID); err != nil {
		return err
	}

	const lockUserQuery = `SELECT id FROM users WHERE id=$1 AND deleted_at IS NULL FOR UPDATE`

	var lockedID uuid.UUID

	if err := tx.QueryRow(ctx, lockUserQuery, userID).Scan(
		&lockedID,
	); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrUnauthorized
		}
		return fmt.Errorf("lock leaving user: %w", err)
	}

	const activityQuery = `
	SELECT a.id, a.organizer_id, a.category_id, a.city_id, a.title,
	a.description, a.location_text, a.starts_at, a.ends_at, a.capacity,
	a.cancelled_at, a.cancellation_reason, a.created_at, a.updated_at
	FROM activities AS a
	WHERE a.id=$1	
	FOR UPDATE;
	`

	var activity domain.Activity
	if err := tx.QueryRow(ctx, activityQuery, activityID).Scan(
		&activity.ID,
		&activity.OrganizerID,
		&activity.CategoryID,
		&activity.CityID,
		&activity.Title,
		&activity.Description,
		&activity.LocationText,
		&activity.StartsAt,
		&activity.EndsAt,
		&activity.Capacity,
		&activity.CancelledAt,
		&activity.CancellationReason,
		&activity.CreatedAt,
		&activity.UpdatedAt,
	); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrActivityNotFound
		}
		return fmt.Errorf("lock left activity: %w", err)
	}

	if err := LeaveActivityTx(ctx, tx, activity, userID, "user_left", decide); err != nil {
		return err
	}
	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit activity leave: %w", err)
	}

	return nil
}
