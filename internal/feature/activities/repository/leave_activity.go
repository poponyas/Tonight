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

func (r *ActivitiesRepository) LeaveActivity(
	ctx context.Context,
	activityID uuid.UUID,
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

	const currentRegistrationQuery = `
	SELECT id, activity_id, user_id, state,
	created_at, waitlisted_at, confirmed_at,
	cancelled_at, cancellation_reason
	FROM registrations
	WHERE state IN ('confirmed', 'waitlisted') AND 
	activity_id=$1 AND user_id=$2
	FOR UPDATE;
	`

	rows, err := tx.Query(ctx, currentRegistrationQuery, activityID, userID)
	if err != nil {
		return fmt.Errorf("query current activity registration: %w", err)
	}

	currentRegistration, err := pgx.CollectExactlyOneRow(rows, pgx.RowToAddrOfStructByName[domain.Registration])
	if err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return nil
		}
		return fmt.Errorf("collect current activity registration: %w", err)
	}

	var confirmedCount int64
	const queryConfirmedCount = `
	SELECT confirmed_count
	FROM activity_availability
	WHERE activity_id=$1;
	`

	if err := tx.QueryRow(ctx, queryConfirmedCount, activityID).Scan(
		&confirmedCount,
	); err != nil {
		if !errors.Is(err, pgx.ErrNoRows) {
			return fmt.Errorf("query confirmed registration count: %w", err)
		}
		confirmedCount = 0
	}

	const queryFirstWaitlisted = `
	SELECT id, activity_id, user_id, state,
	created_at, waitlisted_at, confirmed_at,
	cancelled_at, cancellation_reason
	FROM registrations
	WHERE state='waitlisted' AND activity_id=$1 AND id <> $2
	ORDER BY waitlisted_at, id
	LIMIT 1
	FOR UPDATE;
	`

	rows, err = tx.Query(ctx, queryFirstWaitlisted, activityID, currentRegistration.ID)
	if err != nil {
		return fmt.Errorf("query first waitlisted registration: %w", err)
	}

	waitlistFirstRegistration, err := pgx.CollectExactlyOneRow(rows, pgx.RowToAddrOfStructByName[domain.Registration])
	if err != nil {
		if !errors.Is(err, pgx.ErrNoRows) {
			return fmt.Errorf("collect first waitlisted registration: %w", err)
		}
		waitlistFirstRegistration = nil
	}

	var waitlistHeadUserActive bool
	if waitlistFirstRegistration != nil {
		const waitlistHeadUserQuery = `
		SELECT EXISTS (
			SELECT 1 FROM users
			WHERE id = $1 AND deleted_at IS NULL
		)
		`
		if err := tx.QueryRow(ctx, waitlistHeadUserQuery, waitlistFirstRegistration.UserID).Scan(
			&waitlistHeadUserActive,
		); err != nil {
			return fmt.Errorf("check first waitlisted user availability: %w", err)
		}
	}

	var intervals []domain.ActivityInterval
	if waitlistFirstRegistration != nil && waitlistHeadUserActive {
		const queryScheduleWaited = `
		SELECT a.starts_at, COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours') AS ends_at
		FROM activities AS a
		JOIN registrations AS r ON r.activity_id=a.id
		WHERE r.state IN ('confirmed', 'waitlisted') AND r.user_id=$1
		  AND a.id <> $2 AND a.cancelled_at IS NULL;
		`

		rows, err = tx.Query(ctx, queryScheduleWaited, waitlistFirstRegistration.UserID, activityID)
		if err != nil {
			return fmt.Errorf("query first waitlisted user schedule: %w", err)
		}

		intervals, err = pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityInterval, error) {
			var interval domain.ActivityInterval
			if err := row.Scan(
				&interval.StartsAt,
				&interval.EndsAt,
			); err != nil {
				return domain.ActivityInterval{}, fmt.Errorf("scan first waitlisted user interval: %w", err)
			}

			return interval, nil
		})
		if err != nil {
			return fmt.Errorf("collect first waitlisted user schedule: %w", err)
		}
	}

	promoteWaitlistHead, err := decide(domain.LeaveActivityData{
		Activity:               activity,
		CurrentRegistration:    currentRegistration,
		ConfirmedCount:         confirmedCount,
		WaitlistHead:           waitlistFirstRegistration,
		WaitlistHeadUserActive: waitlistHeadUserActive,
		WaitlistHeadSchedule:   intervals,
	})
	if err != nil {
		return fmt.Errorf("decide activity leave: %w", err)
	}
	if promoteWaitlistHead && waitlistFirstRegistration == nil {
		return errors.New("leave decision requires promotion without a waitlisted registration")
	}

	const queryUpdateCurrentMember = `
	UPDATE registrations
	SET state='cancelled', cancelled_at=clock_timestamp(),
	cancellation_reason='user_left'
	WHERE id=$1 AND state IN ('confirmed', 'waitlisted');
	`
	result, err := tx.Exec(ctx, queryUpdateCurrentMember, currentRegistration.ID)
	if err != nil {
		return fmt.Errorf("cancel leaving registration: %w", err)
	}
	if result.RowsAffected() != 1 {
		return errors.New("locked leaving registration is no longer active")
	}

	if promoteWaitlistHead {
		const queryUpdateFirstInQueue = `
		UPDATE registrations
		SET state='confirmed', confirmed_at=clock_timestamp()
		WHERE id=$1 AND state='waitlisted';
		`
		result, err := tx.Exec(ctx, queryUpdateFirstInQueue, waitlistFirstRegistration.ID)
		if err != nil {
			return fmt.Errorf("promote first waitlisted registration: %w", err)
		}
		if result.RowsAffected() != 1 {
			return errors.New("locked waitlist head is no longer waitlisted")
		}
	}
	if err := tx.Commit(ctx); err != nil {
		return fmt.Errorf("commit activity leave: %w", err)
	}

	return nil
}
