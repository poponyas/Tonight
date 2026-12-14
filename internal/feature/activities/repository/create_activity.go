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

func (r *ActivitiesRepository) CreateActivity(
	ctx context.Context,
	activity domain.Activity,
	checkSchedule func([]domain.ActivityInterval) error,
) (domain.Activity, error) {
	if checkSchedule == nil {
		return domain.Activity{}, fmt.Errorf("schedule check is required: %w", core_errors.ErrInvalidRequest)
	}

	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return domain.Activity{}, fmt.Errorf("begin activity creation: %w", err)
	}
	defer func() {
		rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer rollbackCancel()
		_ = tx.Rollback(rollbackCtx)
	}()
	if err := core_postgres_pool.SetAuditActor(ctx, tx, activity.OrganizerID); err != nil {
		return domain.Activity{}, err
	}

	const lockOrganizerQuery = `
		SELECT id FROM users
		WHERE id = $1 AND deleted_at IS NULL
		FOR UPDATE
	`
	var lockedID uuid.UUID
	if err := tx.QueryRow(ctx, lockOrganizerQuery, activity.OrganizerID).Scan(&lockedID); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return domain.Activity{}, core_errors.ErrUnauthorized
		}
		return domain.Activity{}, fmt.Errorf("lock activity organizer: %w", err)
	}

	const categoryQuery = `
		SELECT EXISTS (
			SELECT 1 FROM categories
			WHERE id = $1 AND is_active
			FOR SHARE
		)
	`
	var categoryExists bool
	if err := tx.QueryRow(ctx, categoryQuery, activity.CategoryID).Scan(&categoryExists); err != nil {
		return domain.Activity{}, fmt.Errorf("check activity category: %w", err)
	}
	if !categoryExists {
		return domain.Activity{}, core_errors.ErrInvalidCategory
	}

	const cityQuery = `
		SELECT EXISTS (
			SELECT 1 FROM cities WHERE id = $1 FOR SHARE
		)
	`
	var cityExists bool
	if err := tx.QueryRow(ctx, cityQuery, activity.CityID).Scan(&cityExists); err != nil {
		return domain.Activity{}, fmt.Errorf("check activity city: %w", err)
	}
	if !cityExists {
		return domain.Activity{}, core_errors.ErrInvalidCity
	}

	const interestsQuery = `
		SELECT id FROM interests
		WHERE id = ANY($1) AND category_id = $2 AND is_active
		ORDER BY id
		FOR SHARE
	`
	rows, err := tx.Query(ctx, interestsQuery, activity.InterestIDs, activity.CategoryID)
	if err != nil {
		return domain.Activity{}, fmt.Errorf("query activity interests: %w", err)
	}
	interestIDs, err := pgx.CollectRows(rows, pgx.RowTo[int64])
	if err != nil {
		return domain.Activity{}, fmt.Errorf("collect activity interests: %w", err)
	}
	if len(interestIDs) != len(activity.InterestIDs) {
		return domain.Activity{}, core_errors.ErrInvalidInterests
	}

	const scheduleQuery = `
		SELECT a.starts_at, a.ends_at
		FROM registrations AS r
		JOIN activities AS a ON a.id = r.activity_id
		WHERE r.user_id = $1
		  AND r.state IN ('confirmed', 'waitlisted')
		  AND a.cancelled_at IS NULL
	`
	rows, err = tx.Query(ctx, scheduleQuery, activity.OrganizerID)
	if err != nil {
		return domain.Activity{}, fmt.Errorf("query organizer schedule: %w", err)
	}
	schedule, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityInterval, error) {
		var interval domain.ActivityInterval
		err := row.Scan(&interval.StartsAt, &interval.EndsAt)
		return interval, err
	})
	if err != nil {
		return domain.Activity{}, fmt.Errorf("collect organizer schedule: %w", err)
	}
	if err := checkSchedule(schedule); err != nil {
		return domain.Activity{}, fmt.Errorf("check organizer schedule: %w", err)
	}

	const insertActivityQuery = `
		INSERT INTO activities (
			organizer_id, category_id, city_id, title, description,
			location_text, starts_at, ends_at, capacity
		)
		VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
		RETURNING id, starts_at, ends_at, created_at, updated_at, cancelled_at, cancellation_reason
	`
	if err := tx.QueryRow(ctx, insertActivityQuery,
		activity.OrganizerID,
		activity.CategoryID,
		activity.CityID,
		activity.Title,
		activity.Description,
		activity.LocationText,
		activity.StartsAt,
		activity.EndsAt,
		activity.Capacity,
	).Scan(&activity.ID, &activity.StartsAt, &activity.EndsAt, &activity.CreatedAt, &activity.UpdatedAt,
		&activity.CancelledAt, &activity.CancellationReason); err != nil {
		return domain.Activity{}, fmt.Errorf("insert activity: %w", err)
	}

	if len(interestIDs) > 0 {
		const insertInterestsQuery = `
			INSERT INTO activity_interests (activity_id, interest_id)
			SELECT $1, id FROM interests WHERE id = ANY($2)
		`
		if _, err := tx.Exec(ctx, insertInterestsQuery, activity.ID, interestIDs); err != nil {
			return domain.Activity{}, fmt.Errorf("insert activity interests: %w", err)
		}
	}

	const insertOrganizerQuery = `
		INSERT INTO registrations (activity_id, user_id, state, confirmed_at)
		VALUES ($1, $2, 'confirmed', now())
	`
	if _, err := tx.Exec(ctx, insertOrganizerQuery, activity.ID, activity.OrganizerID); err != nil {
		return domain.Activity{}, fmt.Errorf("confirm organizer participation: %w", err)
	}
	if err := tx.Commit(ctx); err != nil {
		return domain.Activity{}, fmt.Errorf("commit activity creation: %w", err)
	}

	activity.InterestIDs = interestIDs
	return activity, nil
}
