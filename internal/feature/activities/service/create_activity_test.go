package activities_service_test

import (
	"context"
	"errors"
	"fmt"
	"math/rand/v2"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/joho/godotenv"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

type avatarURL struct {
}

func (a avatarURL) GetURL(
	ctx context.Context,
	objectKey string,
) (string, time.Time, error) {
	return "заглушка", time.Time{}, nil
}

const charset = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

type activityFixtures struct {
	UserID     uuid.UUID
	CityID     int64
	CategoryID int64
	InterestID int64
}

func TestMain(m *testing.M) {
	root, err := findProjectRoot()
	if err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}

	if err := godotenv.Load(filepath.Join(root, ".env")); err != nil {
		fmt.Fprintf(os.Stderr, "load env: %v\n", err)
		os.Exit(1)
	}

	os.Exit(m.Run())
}

func TestCreateActivity(t *testing.T) {
	pool := newTestPool(t)
	if err := resetTestData(t, pool); err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() {
		if err := resetTestData(t, pool); err != nil {
			t.Errorf("cleanup test data: %v", err)
		}
	})

	fixture := createActivityFixtures(t, pool)
	aURL := avatarURL{}
	activityRepository := activities_repository.NewActivitiesRepository(pool)
	activityService := activities_service.NewActivitiesService(activityRepository, aURL)
	input := domain.Activity{
		OrganizerID:  fixture.UserID,
		CategoryID:   fixture.CategoryID,
		CityID:       fixture.CityID,
		Title:        "test_activity",
		LocationText: "here",
		StartsAt:     time.Now().UTC().Add(5 * time.Hour),
		Capacity:     3,
		InterestIDs:  []int64{fixture.InterestID},
	}
	created, err := activityService.CreateActivity(t.Context(), input)
	if err != nil {
		t.Fatalf("create activity: %v", err)
	}
	if created.ID <= 0 {
		t.Fatalf("activity ID must be positive, got %d", created.ID)
	}
	if created.OrganizerID != input.OrganizerID || created.CategoryID != input.CategoryID || created.CityID != input.CityID {
		t.Error("returned activity references do not match input")
	}
	if created.Title != input.Title || created.LocationText != input.LocationText || created.Capacity != input.Capacity {
		t.Error("returned activity fields do not match input")
	}
	if created.Description != nil || created.CancelledAt != nil || created.CancellationReason != nil {
		t.Error("new activity must have no description or cancellation data")
	}
	startsAt := input.StartsAt.Truncate(time.Microsecond)
	endsAt := startsAt.Add(2 * time.Hour)
	if !created.StartsAt.Equal(startsAt) {
		t.Errorf("unexpected starts_at: got %v, want %v", created.StartsAt, startsAt)
	}
	if created.EndsAt == nil || !created.EndsAt.Equal(endsAt) {
		t.Errorf("unexpected ends_at: got %v, want %v", created.EndsAt, endsAt)
	}
	if created.CreatedAt.IsZero() || created.UpdatedAt.IsZero() || created.UpdatedAt.Before(created.CreatedAt) {
		t.Error("activity creation and update timestamps are invalid")
	}
	if len(created.InterestIDs) != 1 || created.InterestIDs[0] != fixture.InterestID {
		t.Errorf("unexpected returned interests: %v", created.InterestIDs)
	}

	const activityQuery = `
		SELECT EXISTS (
			SELECT 1 FROM activities
			WHERE id = $1 AND organizer_id = $2 AND category_id = $3 AND city_id = $4
			  AND title = $5 AND location_text = $6 AND starts_at = $7 AND ends_at = $8
			  AND capacity = $9 AND created_at = $10 AND updated_at = $11
			  AND description IS NULL AND cancelled_at IS NULL AND cancellation_reason IS NULL
		)
	`
	var activityMatches bool
	if err := pool.Pool.QueryRow(t.Context(), activityQuery,
		created.ID, fixture.UserID, fixture.CategoryID, fixture.CityID,
		input.Title, input.LocationText, startsAt, endsAt, input.Capacity,
		created.CreatedAt, created.UpdatedAt,
	).Scan(&activityMatches); err != nil {
		t.Fatalf("query created activity: %v", err)
	}
	if !activityMatches {
		t.Error("stored activity does not match expected values")
	}

	const interestsQuery = `
		SELECT count(*), count(*) FILTER (WHERE interest_id = $2)
		FROM activity_interests
		WHERE activity_id = $1
	`
	var interestsCount, selectedInterestCount int64
	if err := pool.Pool.QueryRow(t.Context(), interestsQuery, created.ID, fixture.InterestID).Scan(
		&interestsCount, &selectedInterestCount,
	); err != nil {
		t.Fatalf("query activity interests: %v", err)
	}
	if interestsCount != 1 || selectedInterestCount != 1 {
		t.Errorf("expected one selected interest, got total=%d selected=%d", interestsCount, selectedInterestCount)
	}

	const registrationQuery = `
		SELECT id, activity_id, user_id, state, created_at,
		       waitlisted_at, confirmed_at, cancelled_at, cancellation_reason
		FROM registrations
		WHERE activity_id = $1
	`
	var registration domain.Registration
	if err := pool.Pool.QueryRow(t.Context(), registrationQuery, created.ID).Scan(
		&registration.ID, &registration.ActivityID, &registration.UserID, &registration.State,
		&registration.CreatedAt, &registration.WaitlistedAt, &registration.ConfirmedAt,
		&registration.CancelledAt, &registration.CancellationReason,
	); err != nil {
		t.Fatalf("query organizer registration: %v", err)
	}
	if registration.ID <= 0 || registration.ActivityID != created.ID || registration.UserID != fixture.UserID {
		t.Error("organizer registration has incorrect identifiers")
	}
	if registration.State != domain.RegistrationConfirmed || registration.ConfirmedAt == nil || registration.ConfirmedAt.IsZero() {
		t.Error("organizer must have confirmed participation with confirmation time")
	}
	if registration.CreatedAt.IsZero() || registration.WaitlistedAt != nil || registration.CancelledAt != nil || registration.CancellationReason != nil {
		t.Error("organizer registration has incorrect timestamps or cancellation data")
	}

	const auditQuery = `
		SELECT count(*),
		       count(*) FILTER (
		           WHERE operation = 'INSERT' AND actor_id = $3
		             AND occurred_at IS NOT NULL AND old_data IS NULL
		       ),
		       count(*) FILTER (
		           WHERE entity_type = 'activities' AND entity_id = $1
		             AND new_data = (SELECT to_jsonb(a) FROM activities AS a WHERE a.id = $1)
		       ),
		       count(*) FILTER (
		           WHERE entity_type = 'registrations' AND entity_id = $2
		             AND new_data = (SELECT to_jsonb(r) FROM registrations AS r WHERE r.id = $2)
		       )
		FROM audit_log
	`
	var auditCount, validAuditCount, activityAuditCount, registrationAuditCount int64
	if err := pool.Pool.QueryRow(t.Context(), auditQuery, created.ID, registration.ID, fixture.UserID).Scan(
		&auditCount, &validAuditCount, &activityAuditCount, &registrationAuditCount,
	); err != nil {
		t.Fatalf("query creation audit: %v", err)
	}
	if auditCount != 2 || validAuditCount != 2 || activityAuditCount != 1 || registrationAuditCount != 1 {
		t.Errorf("unexpected creation audit: total=%d valid=%d activities=%d registrations=%d",
			auditCount, validAuditCount, activityAuditCount, registrationAuditCount)
	}
}

func TestCreateActivityRollback(t *testing.T) {
	pool := newTestPool(t)
	if err := resetTestData(t, pool); err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() {
		if err := resetTestData(t, pool); err != nil {
			t.Errorf("cleanup test data: %v", err)
		}
	})

	fixture := createActivityFixtures(t, pool)
	aURL := avatarURL{}
	activityRepository := activities_repository.NewActivitiesRepository(pool)
	activityService := activities_service.NewActivitiesService(activityRepository, aURL)
	input := domain.Activity{
		OrganizerID:  fixture.UserID,
		CategoryID:   fixture.CategoryID,
		CityID:       fixture.CityID,
		Title:        "test_activity",
		LocationText: "here",
		StartsAt:     time.Now().UTC().Add(5 * time.Hour),
		Capacity:     3,
		InterestIDs:  []int64{fixture.InterestID},
	}

	const dropTrigger = `
		DROP TRIGGER IF EXISTS test_reject_organizer_registration ON registrations;
		DROP FUNCTION IF EXISTS test_reject_organizer_registration();
	`
	t.Cleanup(func() {
		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		if _, err := pool.Pool.Exec(ctx, dropTrigger); err != nil {
			t.Errorf("remove rollback test trigger: %v", err)
		}
	})

	const createTrigger = `
		CREATE FUNCTION test_reject_organizer_registration()
		RETURNS TRIGGER
		LANGUAGE plpgsql AS $$
		BEGIN
			IF EXISTS (
				SELECT 1 FROM activities AS a
				WHERE a.id = NEW.activity_id AND a.organizer_id = NEW.user_id
			) THEN
				RAISE EXCEPTION 'forced organizer registration failure';
			END IF;
			RETURN NEW;
		END;
		$$;

		CREATE TRIGGER test_reject_organizer_registration
		BEFORE INSERT ON registrations
		FOR EACH ROW
		EXECUTE FUNCTION test_reject_organizer_registration();
	`
	if _, err := pool.Pool.Exec(t.Context(), createTrigger); err != nil {
		t.Fatalf("install rollback test trigger: %v", err)
	}

	_, err := activityService.CreateActivity(t.Context(), input)
	if err == nil {
		t.Fatal("expected organizer registration failure")
	}
	var pgErr *pgconn.PgError
	if !errors.As(err, &pgErr) {
		t.Fatalf("expected PostgreSQL error, got %v", err)
	}
	if pgErr.Code != "P0001" || pgErr.Message != "forced organizer registration failure" {
		t.Fatalf("unexpected PostgreSQL error: %v", pgErr)
	}

	const rollbackQuery = `
		SELECT (SELECT count(*) FROM activities),
		       (SELECT count(*) FROM activity_interests),
		       (SELECT count(*) FROM registrations),
		       (SELECT count(*) FROM audit_log)
	`
	var activitiesCount, interestsCount, registrationsCount, auditCount int64
	if err := pool.Pool.QueryRow(t.Context(), rollbackQuery).Scan(
		&activitiesCount, &interestsCount, &registrationsCount, &auditCount,
	); err != nil {
		t.Fatalf("query rolled back data: %v", err)
	}
	if activitiesCount != 0 || interestsCount != 0 || registrationsCount != 0 || auditCount != 0 {
		t.Errorf("partial creation survived rollback: activities=%d interests=%d registrations=%d audit=%d",
			activitiesCount, interestsCount, registrationsCount, auditCount)
	}

	const fixturesQuery = `
		SELECT EXISTS (SELECT 1 FROM users WHERE id = $1),
		       EXISTS (SELECT 1 FROM cities WHERE id = $2),
		       EXISTS (SELECT 1 FROM categories WHERE id = $3),
		       EXISTS (SELECT 1 FROM interests WHERE id = $4 AND category_id = $3),
		       EXISTS (SELECT 1 FROM profiles WHERE user_id = $1 AND city_id = $2)
	`
	var userExists, cityExists, categoryExists, interestExists, profileExists bool
	if err := pool.Pool.QueryRow(t.Context(), fixturesQuery,
		fixture.UserID, fixture.CityID, fixture.CategoryID, fixture.InterestID,
	).Scan(&userExists, &cityExists, &categoryExists, &interestExists, &profileExists); err != nil {
		t.Fatalf("query fixtures after rollback: %v", err)
	}
	if !userExists || !cityExists || !categoryExists || !interestExists || !profileExists {
		t.Error("rollback must preserve fixtures committed before activity creation")
	}
}

func findProjectRoot() (string, error) {
	dir, err := os.Getwd()
	if err != nil {
		return "", err
	}

	for {
		_, err := os.Stat(filepath.Join(dir, "go.mod"))
		if err == nil {
			return dir, nil
		}
		if !errors.Is(err, os.ErrNotExist) {
			return "", err
		}

		parent := filepath.Dir(dir)
		if parent == dir {
			return "", fmt.Errorf("go.mod not found")
		}
		dir = parent
	}
}

func newTestPool(t *testing.T) *core_postgres_pool.Pool {
	t.Helper()
	pool, err := core_postgres_pool.NewPool(t.Context(), core_postgres_pool.NewConfigMustTest())
	if err != nil {
		t.Fatalf("init pgx pool: %v", err)
	}

	t.Cleanup(pool.Pool.Close)
	return pool
}

func createActivityFixtures(
	t *testing.T,
	pool *core_postgres_pool.Pool,
) activityFixtures {
	t.Helper()

	tx, err := pool.Pool.Begin(t.Context())
	if err != nil {
		t.Fatalf("begin activity fixtures: %v", err)
	}
	defer func() {
		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = tx.Rollback(ctx)
	}()

	var fixtures activityFixtures
	const userQuery = `
		INSERT INTO users (email, password_hash)
		VALUES ($1, $2)
		RETURNING id
	`
	userEmail := randomString(t, 15) + "@example.invalid"
	if err := tx.QueryRow(t.Context(), userQuery, userEmail, randomString(t, 64)).Scan(&fixtures.UserID); err != nil {
		t.Fatalf("insert fixture user: %v", err)
	}

	const cityQuery = `
		INSERT INTO cities (name, region_name, time_zone)
		VALUES ($1, $2, $3)
		RETURNING id
	`
	if err := tx.QueryRow(t.Context(), cityQuery, "Тестовый город", "Тестовый регион", "Europe/Moscow").Scan(&fixtures.CityID); err != nil {
		t.Fatalf("insert fixture city: %v", err)
	}

	const categoryQuery = `
		INSERT INTO categories (name, is_active)
		VALUES ($1, true)
		RETURNING id
	`
	if err := tx.QueryRow(t.Context(), categoryQuery, "Категория "+randomString(t, 15)).Scan(&fixtures.CategoryID); err != nil {
		t.Fatalf("insert fixture category: %v", err)
	}

	const interestQuery = `
		INSERT INTO interests (category_id, name, is_active)
		VALUES ($1, $2, true)
		RETURNING id
	`
	if err := tx.QueryRow(t.Context(), interestQuery, fixtures.CategoryID, "Тестовый интерес").Scan(&fixtures.InterestID); err != nil {
		t.Fatalf("insert fixture interest: %v", err)
	}

	const profileQuery = `
		INSERT INTO profiles (user_id, display_name, city_id)
		VALUES ($1, $2, $3)
	`
	if _, err := tx.Exec(t.Context(), profileQuery, fixtures.UserID, "Тестовый организатор", fixtures.CityID); err != nil {
		t.Fatalf("insert fixture profile: %v", err)
	}

	if err := tx.Commit(t.Context()); err != nil {
		t.Fatalf("commit activity fixtures: %v", err)
	}
	return fixtures
}

func resetTestData(
	t *testing.T,
	pool *core_postgres_pool.Pool,
) error {
	t.Helper()
	ctx, cancel := context.WithTimeout(context.Background(), time.Second*5)
	defer cancel()

	const query = `
	TRUNCATE TABLE
		cities,
		interests,
		categories,
		profiles,
		users,
		registration_attempts,
		audit_log
	RESTART IDENTITY CASCADE;
	`

	_, err := pool.Pool.Exec(ctx, query)
	if err != nil {
		return fmt.Errorf("truncate test tables: %w", err)
	}
	return nil
}

func randomString(
	t *testing.T,
	length int,
) string {
	t.Helper()
	var sb strings.Builder
	sb.Grow(length)

	for range length {
		idx := rand.IntN(len(charset))
		sb.WriteByte(charset[idx])
	}

	return sb.String()
}
