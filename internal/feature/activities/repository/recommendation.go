package activities_repository

import (
	"context"
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *ActivitiesRepository) GetRecommendationInput(
	ctx context.Context, userID uuid.UUID,
) (domain.RecommendationInput, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	var input domain.RecommendationInput
	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{
		IsoLevel:   pgx.RepeatableRead,
		AccessMode: pgx.ReadOnly,
	})
	if err != nil {
		return input, fmt.Errorf("begin recommendations read: %w", err)
	}
	defer tx.Rollback(ctx)

	err = tx.QueryRow(ctx, `
        SELECT p.city_id, ARRAY(
            SELECT ui.interest_id FROM user_interests AS ui WHERE ui.user_id = p.user_id
        )
        FROM profiles AS p WHERE p.user_id = $1
    `, userID).Scan(&input.CityID, &input.InterestIDs)
	if errors.Is(err, pgx.ErrNoRows) {
		return input, core_errors.ErrProfileNotFound
	}
	if err != nil {
		return input, fmt.Errorf("load recommendation preferences: %w", err)
	}

	const statement = `SELECT ` + activityListColumns + `, ARRAY(
        SELECT ai.interest_id FROM activity_interests AS ai WHERE ai.activity_id = a.id
    ) ` + activityListJoins + `
    WHERE a.cancelled_at IS NULL
      AND a.starts_at > statement_timestamp()
      AND a.capacity > COALESCE(av.confirmed_count, 0)
      AND a.organizer_id <> $1
      AND NOT EXISTS (
          SELECT 1 FROM registrations AS r
          WHERE r.activity_id = a.id AND r.user_id = $1
            AND r.state IN ('confirmed', 'waitlisted')
      )
    `
	rows, err := tx.Query(ctx, statement, userID)
	if err != nil {
		return input, fmt.Errorf("query recommendation candidates: %w", err)
	}
	input.Candidates, err = pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.RecommendationCandidate, error) {
		var candidate domain.RecommendationCandidate
		err := scanActivityListItem(row, &candidate.ActivityListItem, &candidate.InterestIDs)
		return candidate, err
	})
	if err != nil {
		return input, fmt.Errorf("read recommendation candidates: %w", err)
	}
	if err := tx.Commit(ctx); err != nil {
		return input, fmt.Errorf("finish recommendations read: %w", err)
	}
	return input, nil
}
