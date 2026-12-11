package activity_chat_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
)

func (r *ActivityChatRepository) GetChatAccess(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
) (bool, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
		SELECT EXISTS (
			SELECT 1
			FROM registrations AS r
			WHERE r.activity_id = $1 AND r.user_id = $2 AND r.state = 'confirmed'
		)
	`

	var access bool
	if err := r.pool.Pool.QueryRow(ctx, query, activityID, userID).Scan(
		&access,
	); err != nil {
		return false, fmt.Errorf("query chat access: %w", err)
	}

	return access, nil
}
