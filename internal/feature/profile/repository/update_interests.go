package profile_repository

import (
	"context"
	"errors"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *ProfileRepository) UpdateInterests(
	ctx context.Context,
	userID uuid.UUID,
	interestIDs []int64,
) ([]domain.Interest, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()
	tx, err := r.pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return nil, fmt.Errorf("begin interests update: %w", err)
	}
	defer tx.Rollback(ctx)

	var lockedID uuid.UUID
	err = tx.QueryRow(ctx, `SELECT id FROM users WHERE id = $1 AND deleted_at IS NULL FOR UPDATE`, userID).Scan(&lockedID)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, core_errors.ErrUnauthorized
	}
	if err != nil {
		return nil, fmt.Errorf("lock profile user: %w", err)
	}
	err = tx.QueryRow(ctx, `SELECT user_id FROM profiles WHERE user_id = $1 FOR UPDATE`, userID).Scan(&lockedID)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, core_errors.ErrNoRows
	}
	if err != nil {
		return nil, fmt.Errorf("lock profile: %w", err)
	}

	rows, err := tx.Query(ctx, `SELECT interest_id FROM user_interests WHERE user_id = $1`, userID)
	if err != nil {
		return nil, fmt.Errorf("query selected interests: %w", err)
	}
	currentIDs, err := pgx.CollectRows(rows, pgx.RowTo[int64])
	if err != nil {
		return nil, fmt.Errorf("collect selected interests: %w", err)
	}
	current := make(map[int64]struct{}, len(currentIDs))
	for _, id := range currentIDs {
		current[id] = struct{}{}
	}

	const availableQuery = `
		SELECT i.id, i.category_id, i.name, i.is_active, c.is_active
		FROM interests AS i
		JOIN categories AS c ON c.id = i.category_id
		WHERE i.id = ANY($1)
		ORDER BY i.id
		FOR SHARE OF i, c
	`
	rows, err = tx.Query(ctx, availableQuery, interestIDs)
	if err != nil {
		return nil, fmt.Errorf("query requested interests: %w", err)
	}
	interests := make([]domain.Interest, 0, len(interestIDs))
	var unavailable bool
	for rows.Next() {
		var interest domain.Interest
		var categoryActive bool
		if err := rows.Scan(&interest.ID, &interest.CategoryID, &interest.Name, &interest.IsActive, &categoryActive); err != nil {
			rows.Close()
			return nil, fmt.Errorf("scan requested interest: %w", err)
		}
		if _, selected := current[interest.ID]; !selected && (!interest.IsActive || !categoryActive) {
			unavailable = true
		}
		interests = append(interests, interest)
	}
	if err := rows.Err(); err != nil {
		return nil, fmt.Errorf("read requested interests: %w", err)
	}
	rows.Close()
	if unavailable || len(interests) != len(interestIDs) {
		return nil, core_errors.ErrInvalidInterests
	}

	const deleteQuery = `DELETE FROM user_interests WHERE user_id = $1 AND NOT (interest_id = ANY($2))`
	if _, err := tx.Exec(ctx, deleteQuery, userID, interestIDs); err != nil {
		return nil, fmt.Errorf("remove deselected interests: %w", err)
	}
	const insertQuery = `
		INSERT INTO user_interests (user_id, interest_id)
		SELECT $1, id FROM interests WHERE id = ANY($2)
		ON CONFLICT (user_id, interest_id) DO NOTHING
	`
	if _, err := tx.Exec(ctx, insertQuery, userID, interestIDs); err != nil {
		return nil, fmt.Errorf("insert selected interests: %w", err)
	}
	if _, err := tx.Exec(ctx, `UPDATE profiles SET updated_at = clock_timestamp() WHERE user_id = $1`, userID); err != nil {
		return nil, fmt.Errorf("update profile timestamp: %w", err)
	}
	if err := tx.Commit(ctx); err != nil {
		return nil, fmt.Errorf("commit interests update: %w", err)
	}
	return interests, nil
}
