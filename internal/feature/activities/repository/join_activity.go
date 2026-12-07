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
)

func (r *ActivitiesRepository) JoinActivity(
	ctx context.Context,
	activityID uuid.UUID,
	userID uuid.UUID,
	decide func(domain.JoinActivityData) (domain.Registration, error),
) (domain.Registration, error) {
	if decide == nil {
		return domain.Registration{}, fmt.Errorf("registration decision is required: %w", core_errors.ErrInvalidRequest)
	}

	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return domain.Registration{}, fmt.Errorf("begin activity join: %w", err)
	}
	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer rollbackCancel()
		_ = tx.Rollback(rollbackCtx)
	}()

	const lockUserQuery = `
		SELECT id FROM users
		WHERE id = $1 AND deleted_at IS NULL
		FOR UPDATE
	`
	var lockedID uuid.UUID
	if err := tx.QueryRow(ctx, lockUserQuery, userID).Scan(&lockedID); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return domain.Registration{}, core_errors.ErrUnauthorized
		}
		return domain.Registration{}, fmt.Errorf("lock joining user: %w", err)
	}

	const lockActivityQuery = `
		SELECT a.id, a.organizer_id, a.category_id, a.city_id,
		       a.title, a.description, a.location_text, a.starts_at,
		       COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours') AS ends_at,
		       a.capacity, a.cancelled_at, a.cancellation_reason,
		       a.created_at, a.updated_at
		FROM activities AS a
		WHERE a.id = $1
		FOR UPDATE
	`
	var activity domain.Activity
	if err := tx.QueryRow(ctx, lockActivityQuery, activityID).Scan(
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
			return domain.Registration{}, core_errors.ErrActivityNotFound
		}
		return domain.Registration{}, fmt.Errorf("lock joined activity: %w", err)
	}

	const scheduleQuery = `
		SELECT a.starts_at, a.ends_at
		FROM registrations AS r
		JOIN activities AS a ON a.id = r.activity_id
		WHERE r.user_id = $1
		  AND r.state IN ('confirmed', 'waitlisted')
		  AND a.cancelled_at IS NULL
	`
	rows, err := tx.Query(ctx, scheduleQuery, userID)
	if err != nil {
		return domain.Registration{}, fmt.Errorf("query joining user schedule: %w", err)
	}
	intervals, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityInterval, error) {
		var interval domain.ActivityInterval
		err := row.Scan(&interval.StartsAt, &interval.EndsAt)
		return interval, err
	})
	if err != nil {
		return domain.Registration{}, fmt.Errorf("collect joining user schedule: %w", err)
	}

	const participationQuery = `
		SELECT EXISTS (
			SELECT 1 FROM registrations
			WHERE activity_id = $1 AND user_id = $2
			  AND state IN ('confirmed', 'waitlisted')
		), (
			SELECT count(*) FROM registrations
			WHERE activity_id = $1 AND state = 'confirmed'
		), EXISTS (
			SELECT 1 FROM registrations
			WHERE activity_id = $1 AND state = 'waitlisted'
		)
	`
	data := domain.JoinActivityData{
		Activity: activity,
		Schedule: intervals,
	}
	if err := tx.QueryRow(ctx, participationQuery, activityID, userID).Scan(
		&data.HasActiveRegistration,
		&data.ConfirmedCount,
		&data.HasWaitlist,
	); err != nil {
		return domain.Registration{}, fmt.Errorf("read activity participation: %w", err)
	}

	registration, err := decide(data)
	if err != nil {
		return domain.Registration{}, fmt.Errorf("decide activity registration: %w", err)
	}
	if registration.ActivityID != activityID || registration.UserID != userID {
		return domain.Registration{}, errors.New("registration decision does not match the locked user and activity")
	}

	const insertQuery = `
		INSERT INTO registrations (
			id, activity_id, user_id, state, created_at,
			waitlisted_at, confirmed_at, cancelled_at, cancellation_reason
		)
		VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
		RETURNING id, activity_id, user_id, state, created_at,
		          waitlisted_at, confirmed_at, cancelled_at, cancellation_reason
	`
	if err := tx.QueryRow(ctx, insertQuery,
		registration.ID,
		registration.ActivityID,
		registration.UserID,
		registration.State,
		registration.CreatedAt,
		registration.WaitlistedAt,
		registration.ConfirmedAt,
		registration.CancelledAt,
		registration.CancellationReason,
	).Scan(
		&registration.ID,
		&registration.ActivityID,
		&registration.UserID,
		&registration.State,
		&registration.CreatedAt,
		&registration.WaitlistedAt,
		&registration.ConfirmedAt,
		&registration.CancelledAt,
		&registration.CancellationReason,
	); err != nil {
		return domain.Registration{}, fmt.Errorf("insert activity registration: %w", err)
	}
	if err := tx.Commit(ctx); err != nil {
		return domain.Registration{}, fmt.Errorf("commit activity join: %w", err)
	}

	return registration, nil
}
