package activities_service_test

import (
	"errors"
	"testing"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5/pgconn"
)

func checkConstraintError(t *testing.T, err error, code, constraint string) {
	t.Helper()
	var pgErr *pgconn.PgError
	if !errors.As(err, &pgErr) {
		t.Fatalf("ожидалась ошибка PostgreSQL %s (%s), получено: %v", code, constraint, err)
	}
	if pgErr.Code != code || pgErr.ConstraintName != constraint {
		t.Fatalf("ожидалось %s (%s), получено %s (%s): %v",
			code, constraint, pgErr.Code, pgErr.ConstraintName, pgErr)
	}
}

func TestActivityCapacityConstraint(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, pool)
	activity := createEdgeActivity(t, service, organizer, "capacity_constraint_test", time.Now().UTC().Add(5*time.Hour))

	for _, tc := range []struct {
		name     string
		capacity int
	}{
		{name: "zero", capacity: 0},
		{name: "negative", capacity: -1},
	} {
		t.Run(tc.name, func(t *testing.T) {
			before := takeActivityEdgeSnapshot(t, pool)
			_, err := pool.Pool.Exec(t.Context(), `UPDATE activities SET capacity = $1 WHERE id = $2`, tc.capacity, activity.ID)
			checkConstraintError(t, err, "23514", "activities_capacity_positive")
			if after := takeActivityEdgeSnapshot(t, pool); after != before {
				t.Error("отклонённое изменение вместимости изменило данные или аудит")
			}
		})
	}
}

func TestRegistrationActiveEpisodeConstraint(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, pool)
	activity := createEdgeActivity(t, service, organizer, "active_episode_constraint_test", time.Now().UTC().Add(5*time.Hour))

	for _, state := range []string{"confirmed", "waitlisted"} {
		t.Run(state, func(t *testing.T) {
			before := takeActivityEdgeSnapshot(t, pool)
			now := time.Now().UTC()
			var confirmedAt, waitlistedAt *time.Time
			if state == "confirmed" {
				confirmedAt = &now
			} else {
				waitlistedAt = &now
			}
			const query = `
				INSERT INTO registrations (
				    activity_id, user_id, state, created_at, confirmed_at, waitlisted_at
				) VALUES ($1, $2, $3, $4, $5, $6)
			`
			_, err := pool.Pool.Exec(t.Context(), query,
				activity.ID, organizer.UserID, state, now, confirmedAt, waitlistedAt,
			)
			checkConstraintError(t, err, "23505", "registrations_active_episode_unique")
			if after := takeActivityEdgeSnapshot(t, pool); after != before {
				t.Error("отклонённый дубликат активного участия изменил данные или аудит")
			}
		})
	}
}

func TestActivityForeignKeyConstraints(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, pool)
	participant := createActivityFixtures(t, pool)
	activity := createEdgeActivity(t, service, organizer, "foreign_key_constraint_test", time.Now().UTC().Add(5*time.Hour))
	missingUserID := uuid.New()
	now := time.Now().UTC()

	for _, tc := range []struct {
		name       string
		query      string
		args       []any
		constraint string
	}{
		{
			name:       "missing_city",
			query:      `UPDATE activities SET city_id = $1 WHERE id = $2`,
			args:       []any{int64(-1), activity.ID},
			constraint: "activities_city_id_fkey",
		},
		{
			name:       "missing_category",
			query:      `UPDATE activities SET category_id = $1 WHERE id = $2`,
			args:       []any{int64(-1), activity.ID},
			constraint: "activities_category_id_fkey",
		},
		{
			name:       "missing_organizer",
			query:      `UPDATE activities SET organizer_id = $1 WHERE id = $2`,
			args:       []any{missingUserID, activity.ID},
			constraint: "activities_organizer_id_fkey",
		},
		{
			name: "registration_missing_activity",
			query: `INSERT INTO registrations (activity_id, user_id, state, created_at, confirmed_at)
			        VALUES ($1, $2, 'confirmed', $3, $3)`,
			args:       []any{int64(-1), participant.UserID, now},
			constraint: "registrations_activity_id_fkey",
		},
		{
			name: "registration_missing_user",
			query: `INSERT INTO registrations (activity_id, user_id, state, created_at, confirmed_at)
			        VALUES ($1, $2, 'confirmed', $3, $3)`,
			args:       []any{activity.ID, missingUserID, now},
			constraint: "registrations_user_id_fkey",
		},
		{
			name:       "link_missing_interest",
			query:      `INSERT INTO activity_interests (activity_id, interest_id) VALUES ($1, $2)`,
			args:       []any{activity.ID, int64(-1)},
			constraint: "activity_interests_interest_id_fkey",
		},
		{
			name:       "link_missing_activity",
			query:      `INSERT INTO activity_interests (activity_id, interest_id) VALUES ($1, $2)`,
			args:       []any{int64(-1), organizer.InterestID},
			constraint: "activity_interests_activity_id_fkey",
		},
	} {
		t.Run(tc.name, func(t *testing.T) {
			before := takeActivityEdgeSnapshot(t, pool)
			_, err := pool.Pool.Exec(t.Context(), tc.query, tc.args...)
			checkConstraintError(t, err, "23503", tc.constraint)
			if after := takeActivityEdgeSnapshot(t, pool); after != before {
				t.Error("нарушение внешнего ключа изменило данные или аудит")
			}
		})
	}
}
