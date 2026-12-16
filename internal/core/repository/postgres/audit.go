package core_postgres_pool

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5"
)

func SetAuditActor(ctx context.Context, tx pgx.Tx, userID uuid.UUID) error {
	if _, err := tx.Exec(ctx, `SELECT set_config('app.actor_id', $1, true)`, userID.String()); err != nil {
		return fmt.Errorf("set audit actor: %w", err)
	}
	return nil
}
