package activities_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *ActivitiesRepository) GetParticipants(
	ctx context.Context,
	activityID uuid.UUID,
	query domain.ActivityParticipantsQuery,
) ([]domain.ActivityParticipant, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const existsQuery = `SELECT EXISTS (SELECT 1 FROM activities WHERE id = $1)`
	var exists bool
	if err := r.pool.Pool.QueryRow(ctx, existsQuery, activityID).Scan(&exists); err != nil {
		return nil, fmt.Errorf("check activity for participant list: %w", err)
	}
	if !exists {
		return nil, core_errors.ErrActivityNotFound
	}

	const participantsQuery = `
		SELECT p.user_id, p.display_name, p.avatar_object_key
		FROM registrations AS r
		JOIN users AS u ON u.id = r.user_id AND u.deleted_at IS NULL
		JOIN profiles AS p ON p.user_id = u.id
		WHERE r.activity_id = $1 AND r.state = 'confirmed'
		ORDER BY r.confirmed_at, r.id
		LIMIT $2 OFFSET $3
	`
	rows, err := r.pool.Pool.Query(ctx, participantsQuery, activityID, query.Limit, query.Offset)
	if err != nil {
		return nil, fmt.Errorf("query activity participants: %w", err)
	}
	participants, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.ActivityParticipant, error) {
		var participant domain.ActivityParticipant
		err := row.Scan(&participant.UserID, &participant.DisplayName, &participant.AvatarObjectKey)
		return participant, err
	})
	if err != nil {
		return nil, fmt.Errorf("collect activity participants: %w", err)
	}
	return participants, nil
}
