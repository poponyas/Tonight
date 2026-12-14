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

func (r *ActivitiesRepository) DeleteActivity(
	ctx context.Context,
	userID uuid.UUID,
	activityID int64,
	decide func(domain.Activity) (bool, error),
) error {
	if decide == nil {
		return fmt.Errorf("cancellation decision is required: %w", core_errors.ErrInvalidRequest)
	}
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("begin activity cancellation: %w", err)
	}
	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer rollbackCancel()
		_ = tx.Rollback(rollbackCtx)
	}()
	if err := core_postgres_pool.SetAuditActor(ctx, tx, userID); err != nil {
		return err
	}

	const lockUserQuery = `
		SELECT id FROM users
		WHERE id = $1 AND deleted_at IS NULL
		FOR UPDATE
	`
	var lockedID uuid.UUID
	if err := tx.QueryRow(ctx, lockUserQuery, userID).Scan(&lockedID); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrUnauthorized
		}
		return fmt.Errorf("lock cancelling user: %w", err)
	}

	const activityQuery = `
		SELECT id, organizer_id, category_id, city_id,
		       title, description, location_text, starts_at, ends_at,
		       capacity, cancelled_at, cancellation_reason, created_at, updated_at
		FROM activities
		WHERE id = $1
		FOR UPDATE
	`
	var activity domain.Activity
	if err := tx.QueryRow(ctx, activityQuery, activityID).Scan(
		&activity.ID, &activity.OrganizerID, &activity.CategoryID, &activity.CityID,
		&activity.Title, &activity.Description, &activity.LocationText, &activity.StartsAt,
		&activity.EndsAt, &activity.Capacity, &activity.CancelledAt, &activity.CancellationReason,
		&activity.CreatedAt, &activity.UpdatedAt,
	); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return core_errors.ErrActivityNotFound
		}
		return fmt.Errorf("lock cancelled activity: %w", err)
	}

	shouldCancel, err := decide(activity)
	if err != nil {
		return fmt.Errorf("decide activity cancellation: %w", err)
	}
	if !shouldCancel {
		return nil
	}

	const queryCancelActivity = `
	UPDATE activities
	SET cancelled_at=clock_timestamp(),
	cancellation_reason='organizer_cancelled', updated_at=clock_timestamp()
	WHERE id=$1;
	`

	cmd, err := tx.Exec(ctx, queryCancelActivity, activityID)
	if err != nil {
		return fmt.Errorf("cancel activity: %w", err)
	}

	if cmd.RowsAffected() != 1 {
		return errors.New("locked activity was not updated during cancellation")
	}

	const queryCancelRegistrationsActivity = `
	UPDATE registrations
	SET state='cancelled', cancelled_at=clock_timestamp(),
	cancellation_reason='activity_cancelled'
	WHERE activity_id=$1 AND state IN ('confirmed', 'waitlisted');
	`

	if _, err := tx.Exec(ctx, queryCancelRegistrationsActivity, activityID); err != nil {
		return fmt.Errorf("cancel activity registrations: %w", err)
	}

	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit activity cancellation: %w", err)
	}
	return nil
}
