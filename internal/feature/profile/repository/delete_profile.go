package profile_repository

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
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
)

func (r *ProfileRepository) DeleteProfile(
	ctx context.Context,
	userID uuid.UUID,
	decide func(domain.LeaveActivityData) (bool, error),
) (*string, error) {
	if decide == nil {
		return nil, fmt.Errorf("leave decision is required: %w", core_errors.ErrInvalidRequest)
	}
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()
	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return nil, fmt.Errorf("begin account deletion: %w", err)
	}
	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer rollbackCancel()
		_ = tx.Rollback(rollbackCtx)
	}()
	if err := core_postgres_pool.SetAuditActor(ctx, tx, userID); err != nil {
		return nil, err
	}

	var email string
	if err := tx.QueryRow(ctx, `SELECT email FROM users WHERE id=$1 AND deleted_at IS NULL FOR UPDATE`, userID).Scan(&email); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return nil, core_errors.ErrUnauthorized
		}
		return nil, fmt.Errorf("lock deleting account: %w", err)
	}

	var objectKey *string
	err = tx.QueryRow(ctx, `SELECT avatar_object_key FROM profiles WHERE user_id=$1 FOR UPDATE`, userID).Scan(&objectKey)
	if err != nil && !errors.Is(err, pgx.ErrNoRows) {
		return nil, fmt.Errorf("lock deleting profile: %w", err)
	}

	const activitiesQuery = `
  SELECT a.id, a.organizer_id, a.category_id, a.city_id,
         a.title, a.description, a.location_text, a.starts_at, a.ends_at,
         a.capacity, a.cancelled_at, a.cancellation_reason, a.created_at, a.updated_at
  FROM activities AS a
  WHERE a.cancelled_at IS NULL
    AND (a.organizer_id=$1 OR (a.starts_at > clock_timestamp() AND EXISTS (
      SELECT 1 FROM registrations AS r
      WHERE r.activity_id=a.id AND r.user_id=$1
        AND r.state IN ('confirmed', 'waitlisted')
    )))
  ORDER BY a.id
  FOR UPDATE OF a
 `
	rows, err := tx.Query(ctx, activitiesQuery, userID)
	if err != nil {
		return nil, fmt.Errorf("lock account activities: %w", err)
	}
	activities, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.Activity, error) {
		var activity domain.Activity
		err := row.Scan(
			&activity.ID, &activity.OrganizerID, &activity.CategoryID, &activity.CityID,
			&activity.Title, &activity.Description, &activity.LocationText, &activity.StartsAt,
			&activity.EndsAt, &activity.Capacity, &activity.CancelledAt, &activity.CancellationReason,
			&activity.CreatedAt, &activity.UpdatedAt,
		)
		return activity, err
	})
	if err != nil {
		return nil, fmt.Errorf("collect account activities: %w", err)
	}

	for _, activity := range activities {
		if activity.OrganizerID != userID {
			continue
		}
		const cancelActivity = `
   UPDATE activities
   SET cancelled_at=clock_timestamp(), cancellation_reason='account_deleted', updated_at=clock_timestamp()
   WHERE id=$1 AND cancelled_at IS NULL AND starts_at > clock_timestamp()
  `
		result, err := tx.Exec(ctx, cancelActivity, activity.ID)
		if err != nil {
			return nil, fmt.Errorf("cancel deleting organizer activity: %w", err)
		}
		if result.RowsAffected() == 0 {
			continue
		}
		const cancelRegistrations = `
   UPDATE registrations
   SET state='cancelled', cancelled_at=clock_timestamp(), cancellation_reason='activity_cancelled'
   WHERE activity_id=$1 AND state IN ('confirmed', 'waitlisted')
  `
		if _, err := tx.Exec(ctx, cancelRegistrations, activity.ID); err != nil {
			return nil, fmt.Errorf("cancel organizer activity registrations: %w", err)
		}
	}

	for _, activity := range activities {
		if activity.OrganizerID == userID || !activity.StartsAt.After(time.Now()) {
			continue
		}
		if err := activities_repository.LeaveActivityTx(ctx, tx, activity, userID, "account_deleted", decide); err != nil {
			return nil, fmt.Errorf("cancel deleting user registration: %w", err)
		}
	}

	const activeOrganizer = `
		SELECT EXISTS (
			SELECT 1 FROM activities
			WHERE organizer_id=$1 AND cancelled_at IS NULL
			  AND starts_at <= statement_timestamp()
			  AND statement_timestamp() < COALESCE(ends_at, starts_at + INTERVAL '2 hours')
		)
	`
	var inProgress bool
	if err := tx.QueryRow(ctx, activeOrganizer, userID).Scan(&inProgress); err != nil {
		return nil, fmt.Errorf("check active organized activities: %w", err)
	}
	if inProgress {
		return nil, core_errors.ErrActiveOrganizedActivity
	}

	const anonymizeActivities = `
		UPDATE activities
		SET title='Встреча удалённого пользователя', description=NULL,
		    location_text='Место удалено', updated_at=clock_timestamp()
		WHERE organizer_id=$1
	`
	if _, err := tx.Exec(ctx, anonymizeActivities, userID); err != nil {
		return nil, fmt.Errorf("anonymize organized activities: %w", err)
	}
	if _, err := tx.Exec(ctx, `DELETE FROM idempotency_requests WHERE user_id=$1`, userID); err != nil {
		return nil, fmt.Errorf("delete account idempotency requests: %w", err)
	}

	const revokeSessions = `
  UPDATE auth_sessions SET revoked_at=clock_timestamp()
  WHERE user_id=$1 AND revoked_at IS NULL
 `
	if _, err := tx.Exec(ctx, revokeSessions, userID); err != nil {
		return nil, fmt.Errorf("revoke deleted account sessions: %w", err)
	}
	if _, err := tx.Exec(ctx, `DELETE FROM user_interests WHERE user_id=$1`, userID); err != nil {
		return nil, fmt.Errorf("delete account interests: %w", err)
	}
	if _, err := tx.Exec(ctx, `DELETE FROM profiles WHERE user_id=$1`, userID); err != nil {
		return nil, fmt.Errorf("delete account profile: %w", err)
	}
	if _, err := tx.Exec(ctx, `DELETE FROM registration_attempts WHERE email=$1`, email); err != nil {
		return nil, fmt.Errorf("delete account registration attempts: %w", err)
	}
	const deleteAccount = `
  UPDATE users SET deleted_at=clock_timestamp(), email=NULL, password_hash=NULL
  WHERE id=$1 AND deleted_at IS NULL
 `
	result, err := tx.Exec(ctx, deleteAccount, userID)
	if err != nil {
		return nil, fmt.Errorf("anonymize deleted account: %w", err)
	}
	if result.RowsAffected() != 1 {
		return nil, errors.New("locked account was not deleted")
	}
	if err := tx.Commit(ctx); err != nil {
		return nil, fmt.Errorf("commit account deletion: %w", err)
	}
	return objectKey, nil
}
