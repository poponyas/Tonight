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

func (r *ActivitiesRepository) PatchActivity(
	ctx context.Context,
	patch domain.ActivityPatch,
	activityID uuid.UUID,
	userID uuid.UUID,
	decide func(domain.PatchActivityData) (domain.Activity, error),
) (domain.Activity, error) {
	if decide == nil {
		return domain.Activity{}, fmt.Errorf("patch decision is required: %w", core_errors.ErrInvalidRequest)
	}
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return domain.Activity{}, fmt.Errorf("begin activity patch: %w", err)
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
			return domain.Activity{}, core_errors.ErrUnauthorized
		}
		return domain.Activity{}, fmt.Errorf("lock editing user: %w", err)
	}

	const activityQuery = `
        SELECT a.id, a.organizer_id, a.category_id, a.city_id,
               a.title, a.description, a.location_text, a.starts_at,
               COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours'),
               a.capacity, a.cancelled_at, a.cancellation_reason,
               a.created_at, a.updated_at
        FROM activities AS a
        WHERE a.id = $1
        FOR UPDATE OF a
    `
	rows, err := tx.Query(ctx, activityQuery, activityID)
	if err != nil {
		return domain.Activity{}, fmt.Errorf("query activity for patch: %w", err)
	}
	activity, err := pgx.CollectExactlyOneRow(rows, func(row pgx.CollectableRow) (domain.Activity, error) {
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
		if errors.Is(err, pgx.ErrNoRows) {
			return domain.Activity{}, core_errors.ErrActivityNotFound
		}
		return domain.Activity{}, fmt.Errorf("collect activity for patch: %w", err)
	}

	const currentInterestsQuery = `
        SELECT interest_id FROM activity_interests
        WHERE activity_id = $1
        ORDER BY interest_id
    `
	rows, err = tx.Query(ctx, currentInterestsQuery, activityID)
	if err != nil {
		return domain.Activity{}, fmt.Errorf("query current activity interests: %w", err)
	}
	activity.InterestIDs, err = pgx.CollectRows(rows, pgx.RowTo[int64])
	if err != nil {
		return domain.Activity{}, fmt.Errorf("collect current activity interests: %w", err)
	}

	const participantsQuery = `
        SELECT EXISTS (
            SELECT 1 FROM registrations
            WHERE activity_id = $1 AND user_id <> $2
              AND state IN ('confirmed', 'waitlisted')
        )
    `
	data := domain.PatchActivityData{Activity: activity}
	if err := tx.QueryRow(ctx, participantsQuery, activityID, activity.OrganizerID).Scan(&data.HasOtherParticipants); err != nil {
		return domain.Activity{}, fmt.Errorf("check other activity participants: %w", err)
	}

	const scheduleQuery = `
        SELECT a.starts_at, a.ends_at
        FROM registrations AS r
        JOIN activities AS a ON a.id = r.activity_id
        WHERE r.user_id = $1 AND r.state IN ('confirmed', 'waitlisted')
          AND a.id <> $2 AND a.cancelled_at IS NULL
    `
	rows, err = tx.Query(ctx, scheduleQuery, userID, activityID)
	if err != nil {
		return domain.Activity{}, fmt.Errorf("query editing user schedule: %w", err)
	}
	data.Schedule, err = pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityInterval, error) {
		var interval domain.ActivityInterval
		err := row.Scan(&interval.StartsAt, &interval.EndsAt)
		return interval, err
	})
	if err != nil {
		return domain.Activity{}, fmt.Errorf("collect editing user schedule: %w", err)
	}
	updated, err := decide(data)
	if err != nil {
		return domain.Activity{}, fmt.Errorf("decide activity patch: %w", err)
	}
	if updated.ID != activity.ID || updated.OrganizerID != activity.OrganizerID || updated.CategoryID != activity.CategoryID {
		return domain.Activity{}, errors.New("patch decision changes immutable activity identifiers")
	}

	if updated.CityID != activity.CityID {
		const cityQuery = `
            SELECT EXISTS (
                SELECT 1 FROM cities WHERE id = $1 FOR SHARE
            )
        `
		var cityExists bool
		if err := tx.QueryRow(ctx, cityQuery, updated.CityID).Scan(&cityExists); err != nil {
			return domain.Activity{}, fmt.Errorf("check patched activity city: %w", err)
		}
		if !cityExists {
			return domain.Activity{}, core_errors.ErrInvalidCity
		}
	}

	if patch.InterestIDs.Set {
		currentIDs := make(map[int64]struct{}, len(activity.InterestIDs))
		for _, id := range activity.InterestIDs {
			currentIDs[id] = struct{}{}
		}
		const interestsQuery = `
            SELECT i.id, i.is_active, c.is_active
            FROM interests AS i
            JOIN categories AS c ON c.id = i.category_id
            WHERE i.id = ANY($1) AND i.category_id = $2
            ORDER BY i.id
            FOR SHARE OF i, c
        `
		rows, err = tx.Query(ctx, interestsQuery, updated.InterestIDs, activity.CategoryID)
		if err != nil {
			return domain.Activity{}, fmt.Errorf("query patched activity interests: %w", err)
		}
		interestIDs := make([]int64, 0, len(updated.InterestIDs))
		var unavailable bool
		for rows.Next() {
			var id int64
			var interestActive, categoryActive bool
			if err := rows.Scan(&id, &interestActive, &categoryActive); err != nil {
				rows.Close()
				return domain.Activity{}, fmt.Errorf("scan patched activity interest: %w", err)
			}
			if _, selected := currentIDs[id]; !selected && (!interestActive || !categoryActive) {
				unavailable = true
			}
			interestIDs = append(interestIDs, id)
		}
		if err := rows.Err(); err != nil {
			rows.Close()
			return domain.Activity{}, fmt.Errorf("read patched activity interests: %w", err)
		}
		rows.Close()
		if unavailable || len(interestIDs) != len(updated.InterestIDs) {
			return domain.Activity{}, core_errors.ErrInvalidInterests
		}
		updated.InterestIDs = interestIDs
	}

	const updateQuery = `
        UPDATE activities
        SET city_id = $2, title = $3, description = $4, location_text = $5,
            starts_at = $6, ends_at = $7, capacity = $8, updated_at = clock_timestamp()
        WHERE id = $1
        RETURNING id, organizer_id, category_id, city_id, title, description,
                  location_text, starts_at, ends_at, capacity, cancelled_at,
                  cancellation_reason, created_at, updated_at
    `
	if err := tx.QueryRow(ctx, updateQuery,
		activityID, updated.CityID, updated.Title, updated.Description, updated.LocationText,
		updated.StartsAt, updated.EndsAt, updated.Capacity,
	).Scan(
		&updated.ID, &updated.OrganizerID, &updated.CategoryID, &updated.CityID,
		&updated.Title, &updated.Description, &updated.LocationText, &updated.StartsAt,
		&updated.EndsAt, &updated.Capacity, &updated.CancelledAt, &updated.CancellationReason,
		&updated.CreatedAt, &updated.UpdatedAt,
	); err != nil {
		return domain.Activity{}, fmt.Errorf("update activity: %w", err)
	}

	if patch.InterestIDs.Set {
		const deleteInterestsQuery = `
            DELETE FROM activity_interests
            WHERE activity_id = $1 AND NOT (interest_id = ANY($2))
        `
		if _, err := tx.Exec(ctx, deleteInterestsQuery, activityID, updated.InterestIDs); err != nil {
			return domain.Activity{}, fmt.Errorf("remove deselected activity interests: %w", err)
		}
		const insertInterestsQuery = `
            INSERT INTO activity_interests (activity_id, interest_id)
            SELECT $1, id FROM interests WHERE id = ANY($2)
            ON CONFLICT (activity_id, interest_id) DO NOTHING
        `
		if _, err := tx.Exec(ctx, insertInterestsQuery, activityID, updated.InterestIDs); err != nil {
			return domain.Activity{}, fmt.Errorf("insert selected activity interests: %w", err)
		}
	}
	if err := tx.Commit(ctx); err != nil {
		return domain.Activity{}, fmt.Errorf("commit activity patch: %w", err)
	}
	return updated, nil
}
