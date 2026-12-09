package activities_repository

import (
	"context"
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *ActivitiesRepository) GetOrganizerID(
	ctx context.Context,
	activityID uuid.UUID,
) (uuid.UUID, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT organizer_id
	FROM activities AS a
	WHERE a.id=$1;
	`

	var organizerID uuid.UUID
	if err := r.pool.Pool.QueryRow(ctx, query, activityID).Scan(
		&organizerID,
	); err != nil {
		if errors.Is(err, pgx.ErrNoRows) {
			return uuid.Nil, core_errors.ErrActivityNotFound
		}
		return uuid.Nil, fmt.Errorf("get activity organizer: %w", err)
	}

	return organizerID, nil
}
