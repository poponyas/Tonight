package profile_repository

import (
	"context"
	"fmt"
)

func (r *ProfileRepository) GetCity(ctx context.Context, cityID int64) (bool, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
	SELECT EXISTS(
	SELECT 1
	FROM cities
	WHERE id=$1
	);
	`

	var ok bool
	if err := r.pool.Pool.QueryRow(ctx, query, cityID).Scan(&ok); err != nil {
		return false, fmt.Errorf("query row: %w", err)
	}

	return ok, nil
}
