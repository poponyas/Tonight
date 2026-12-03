package profile_repository

import (
	"context"
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

type PatchProfileParams struct {
	UserID      uuid.UUID
	DisplayName *string
	CityID      *int64
	Bio         *string
	BioSet      bool
}

func (r *ProfileRepository) PatchProfile(
	ctx context.Context,
	params PatchProfileParams,
) (domain.Profile, domain.City, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	WITH updated AS (
		UPDATE profiles
		SET display_name = COALESCE($2, display_name),
			city_id = COALESCE($3, city_id),
			bio = CASE WHEN $4 THEN $5 ELSE bio END,
			updated_at = clock_timestamp()
		WHERE user_id = $1
		RETURNING user_id, display_name, city_id, bio, updated_at, avatar_object_key
	)
	SELECT p.user_id, p.display_name, p.city_id, p.bio, p.updated_at, p.avatar_object_key,
		c.id, c.name, c.region_name, c.time_zone,
		i.id, i.category_id, i.name, i.is_active
	FROM updated AS p
	JOIN cities AS c ON c.id = p.city_id
	LEFT JOIN user_interests AS ui ON ui.user_id = p.user_id
	LEFT JOIN interests AS i ON i.id = ui.interest_id
	ORDER BY i.id;
	`

	rows, err := r.pool.Pool.Query(ctx, query, params.UserID, params.DisplayName, params.CityID, params.BioSet, params.Bio)
	var profile domain.Profile
	var city domain.City
	if err == nil {
		profile, city, err = collectProfile(rows)
	}
	if err != nil {
		if errors.Is(err, core_errors.ErrNoRows) {
			return domain.Profile{}, domain.City{}, fmt.Errorf("patch profile: %w", core_errors.ErrNoRows)
		}
		var pgErr *pgconn.PgError
		if errors.As(err, &pgErr) && pgErr.Code == "23503" && pgErr.ConstraintName == "profiles_city_id_fkey" {
			return domain.Profile{}, domain.City{}, fmt.Errorf("patch profile city: %w", core_errors.ErrInvalidCity)
		}
		return domain.Profile{}, domain.City{}, fmt.Errorf("patch profile query: %w", err)
	}
	return profile, city, nil
}
