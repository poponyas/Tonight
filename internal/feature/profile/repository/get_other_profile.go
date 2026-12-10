package profile_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

func (r *ProfileRepository) GetOtherProfile(
	ctx context.Context,
	userID uuid.UUID,
) (domain.Profile, domain.City, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()
	const query = `
		SELECT p.user_id, p.display_name, p.city_id, p.bio, p.updated_at, p.avatar_object_key,
		c.id, c.name, c.region_name, c.time_zone,
		i.id, i.category_id, i.name, i.is_active
		FROM profiles AS p
		JOIN users AS u ON u.id=p.user_id
		JOIN cities AS c ON p.city_id = c.id
		LEFT JOIN user_interests AS ui ON ui.user_id = p.user_id
		LEFT JOIN interests AS i ON i.id = ui.interest_id
		WHERE p.user_id = $1 AND u.deleted_at IS NULL
		ORDER BY i.id
	`
	rows, err := r.pool.Pool.Query(ctx, query, userID)
	if err != nil {
		return domain.Profile{}, domain.City{}, fmt.Errorf("query profile: %w", err)
	}
	return collectProfile(rows)
}
