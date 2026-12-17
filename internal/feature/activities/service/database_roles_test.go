package activities_service_test

import (
	"context"
	"errors"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/google/uuid"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_nullable "github.com/poponyas/Tonight/internal/core/nullable"
	core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
	profile_repository "github.com/poponyas/Tonight/internal/feature/profile/repository"
)

func newRuntimeRolePool(t *testing.T, prefix string) *core_postgres_pool.Pool {
	t.Helper()
	cfg, err := core_postgres_pool.NewConfigTest()
	if err != nil {
		t.Fatal(err)
	}
	cfg.User = os.Getenv(prefix + "_POSTGRES_USER")
	cfg.Password = os.Getenv(prefix + "_POSTGRES_PASSWORD")
	if cfg.User == "" || cfg.Password == "" {
		t.Fatalf("задайте %s_POSTGRES_USER и %s_POSTGRES_PASSWORD; роли настраиваются через make test-db-security", prefix, prefix)
	}
	pool, err := core_postgres_pool.NewPool(t.Context(), cfg)
	if err != nil {
		t.Fatalf("подключение ограниченной роли: %v", err)
	}
	t.Cleanup(pool.Pool.Close)
	var user string
	var elevated bool
	if err := pool.Pool.QueryRow(t.Context(), `SELECT current_user, rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls FROM pg_roles WHERE rolname = current_user`).Scan(&user, &elevated); err != nil {
		t.Fatal(err)
	}
	if user != cfg.User || elevated {
		t.Fatalf("ожидалась обычная роль приложения, получено %s, расширенные права=%t", user, elevated)
	}
	return pool
}

func TestApplicationRoleBusinessOperations(t *testing.T) {
	admin, _ := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, admin)
	participant := createActivityFixtures(t, admin)
	waiting := createActivityFixtures(t, admin)
	pool := newRuntimeRolePool(t, "TEST_APP")
	repository := activities_repository.NewActivitiesRepository(pool)
	service := activities_service.NewActivitiesService(repository, avatarURL{})
	activity := createEdgeActivity(t, service, organizer, "restricted_role_activity", time.Now().UTC().Add(5*time.Hour))
	title := "Название после изменения"
	if _, err := service.PatchActivity(t.Context(), domain.ActivityPatch{Title: core_nullable.Nullable[string]{Value: &title, Set: true}}, organizer.UserID, activity.ID); err != nil {
		t.Fatal(err)
	}
	if _, err := service.JoinActivity(t.Context(), activity.ID, participant.UserID, false); err != nil {
		t.Fatal(err)
	}
	if _, err := service.JoinActivity(t.Context(), activity.ID, waiting.UserID, true); err != nil {
		t.Fatal(err)
	}
	if err := service.LeaveActivity(t.Context(), activity.ID, participant.UserID); err != nil {
		t.Fatal(err)
	}
	if _, err := repository.GetActivity(t.Context(), activity.ID, waiting.UserID); err != nil {
		t.Fatal(err)
	}
	if _, err := repository.GetRecommendationInput(t.Context(), participant.UserID); err != nil {
		t.Fatal(err)
	}
	if err := repository.RefreshActivityStatistics(t.Context()); err != nil {
		t.Fatalf("обновление MATERIALIZED VIEW ограниченной ролью: %v", err)
	}
	if _, err := repository.MyStatistics(t.Context(), organizer.UserID, int64(time.Now().UTC().Year()), int64(time.Now().UTC().Month())); err != nil {
		t.Fatal(err)
	}
	if _, err := repository.AppStatistics(t.Context(), time.Now().Add(-time.Hour), time.Now().Add(time.Hour)); err != nil {
		t.Fatal(err)
	}
	if _, err := repository.WaitlistStatistics(t.Context(), time.Now().Add(-24*time.Hour), time.Now().Add(24*time.Hour), nil); err != nil {
		t.Fatal(err)
	}
	if err := service.DeleteActivity(t.Context(), organizer.UserID, activity.ID); err != nil {
		t.Fatal(err)
	}

	profiles := profile_repository.NewProfileRepository(pool)
	name := "Профиль ограниченной роли"
	if _, _, err := profiles.PatchProfile(t.Context(), profile_repository.PatchProfileParams{UserID: participant.UserID, DisplayName: &name}); err != nil {
		t.Fatal(err)
	}
	if _, err := profiles.UpdateInterests(t.Context(), participant.UserID, []int64{participant.InterestID}); err != nil {
		t.Fatal(err)
	}
	if _, err := profiles.DeleteProfile(t.Context(), participant.UserID, func(data domain.LeaveActivityData) (bool, error) { return data.CanPromoteWaitlistHead(time.Now()), nil }); err != nil {
		t.Fatal(err)
	}
	var auditCount int64
	if err := admin.Pool.QueryRow(t.Context(), `SELECT count(*) FROM audit_log`).Scan(&auditCount); err != nil || auditCount == 0 {
		t.Fatalf("триггеры должны записывать аудит при работе ограниченной роли: %d, %v", auditCount, err)
	}
}

func TestApplicationRoleRegistrationAndPasswordReset(t *testing.T) {
	admin, _ := newActivityEdgeEnvironment(t)
	fixture := createActivityFixtures(t, admin)
	pool := newRuntimeRolePool(t, "TEST_APP")
	repository := auth_repository.NewAuthRepository(pool)
	now := time.Now().UTC()
	tokenHash := strings.Repeat("a", 64)
	attemptID, err := repository.CreateRegistrationAttempt(t.Context(), auth_repository.CreateRegistrationAttemptParams{
		Email: uuid.NewString() + "@example.invalid", PasswordHash: "test-password-hash", TokenHash: tokenHash,
		CodeHash: strings.Repeat("b", 64), ExpiresAt: now.Add(time.Hour), CodeExpiresAt: now.Add(5 * time.Minute),
	})
	if err != nil {
		t.Fatal(err)
	}
	if err := repository.SentCodeSuccessfully(t.Context(), attemptID); err != nil {
		t.Fatal(err)
	}
	if err := repository.UpdateRegistrationAttempt(t.Context(), tokenHash, func(attempt *auth_repository.RegistrationAttemptModel) error { attempt.Status = "verified"; return nil }); err != nil {
		t.Fatal(err)
	}
	userID, sessionID := uuid.New(), uuid.New()
	if err := repository.CompleteRegistration(t.Context(), auth_repository.CompleteRegistrationParams{
		UserID: userID, SessionID: sessionID, RegistrationTokenHash: tokenHash,
		RefreshTokenHash: strings.Repeat("c", 64), RefreshTokenExpiresAt: now.Add(72 * time.Hour),
		DisplayName: "Новый пользователь", CityID: fixture.CityID, InterestIDs: []int64{fixture.InterestID},
	}); err != nil {
		t.Fatalf("регистрация ограниченной ролью: %v", err)
	}
	if _, err := repository.GetActiveSession(t.Context(), userID, sessionID); err != nil {
		t.Fatal(err)
	}
	if err := repository.RotateRefreshToken(t.Context(), strings.Repeat("c", 64), func(auth_repository.AuthSessionModel) (string, error) { return strings.Repeat("d", 64), nil }); err != nil {
		t.Fatal(err)
	}
	var email string
	if err := admin.Pool.QueryRow(t.Context(), `SELECT email FROM users WHERE id=$1`, userID).Scan(&email); err != nil {
		t.Fatal(err)
	}
	resetID, created, err := repository.CreatePasswordResetAttempt(t.Context(), auth_repository.CreatePasswordResetAttemptParams{
		UserID: userID, Email: email, CodeHash: strings.Repeat("e", 64), ExpiresAt: now.Add(time.Hour),
	})
	if err != nil || !created {
		t.Fatalf("создание восстановления: %t, %v", created, err)
	}
	if err := repository.MarkPasswordResetCodeSent(t.Context(), resetID); err != nil {
		t.Fatal(err)
	}
	if err := repository.CompletePasswordReset(t.Context(), email, func(attempt *auth_repository.PasswordResetAttemptModel) (string, error) {
		usedAt := time.Now().UTC()
		attempt.UsedAt = &usedAt
		return "new-test-password-hash", nil
	}); err != nil {
		t.Fatal(err)
	}
	var changed, revoked bool
	if err := admin.Pool.QueryRow(t.Context(), `SELECT password_hash = 'new-test-password-hash', EXISTS (SELECT 1 FROM auth_sessions WHERE id=$2 AND revoked_at IS NOT NULL) FROM users WHERE id=$1`, userID, sessionID).Scan(&changed, &revoked); err != nil || !changed || !revoked {
		t.Fatalf("восстановление должно менять пароль и отзывать сессию: %t %t %v", changed, revoked, err)
	}
}

func TestChatRoleMessages(t *testing.T) {
	admin, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, admin)
	activity := createEdgeActivity(t, service, organizer, "restricted_chat", time.Now().UTC().Add(5*time.Hour))
	pool := newRuntimeRolePool(t, "TEST_CHAT")
	var id int64
	if err := pool.Pool.QueryRow(t.Context(), `INSERT INTO chat_messages (room_id, user_id, text) VALUES ($1, $2, 'Проверка роли чата') RETURNING id`, activity.ID, organizer.UserID).Scan(&id); err != nil {
		t.Fatal(err)
	}
	var text string
	if err := pool.Pool.QueryRow(t.Context(), `SELECT text FROM chat_messages WHERE id=$1`, id).Scan(&text); err != nil || text != "Проверка роли чата" {
		t.Fatalf("чтение сообщения: %q, %v", text, err)
	}
}

func TestRuntimeRolesDeniedPrivileges(t *testing.T) {
	admin, _ := newActivityEdgeEnvironment(t)
	createActivityFixtures(t, admin)
	for _, prefix := range []string{"TEST_APP", "TEST_CHAT"} {
		t.Run(prefix, func(t *testing.T) {
			pool := newRuntimeRolePool(t, prefix)
			queries := []string{
				`CREATE TABLE public.test_forbidden_table (id INTEGER)`,
				`CREATE TEMP TABLE test_forbidden_temp (id INTEGER)`,
				`CREATE SCHEMA test_forbidden_schema`,
				`ALTER TABLE public.activities ADD COLUMN test_forbidden INTEGER`,
				`DROP TABLE public.activities CASCADE`,
				`TRUNCATE public.activities CASCADE`,
				`UPDATE public.audit_log SET operation = 'DELETE'`,
				`DELETE FROM public.audit_log`,
				`SELECT * FROM public.schema_migrations`,
				`UPDATE public.categories SET name = 'Запрещено'`,
				`UPDATE public.categories SET is_active = false`,
				`UPDATE public.users SET role = 'admin'`,
			}
			if prefix == "TEST_CHAT" {
				queries = append(queries, `SELECT password_hash FROM public.users`, `SELECT * FROM public.auth_sessions`, `SELECT * FROM public.registration_attempts`, `DELETE FROM public.chat_messages`, `UPDATE public.chat_messages SET text='Запрещено'`, `CALL public.refresh_daily_activity_stats()`)
			} else {
				queries = append(queries, `SELECT * FROM public.chat_messages`, `DELETE FROM public.activities`, `SELECT * FROM public.audit_log`)
			}
			for _, query := range queries {
				t.Run(query, func(t *testing.T) {
					tx, err := pool.Pool.Begin(t.Context())
					if err != nil {
						t.Fatal(err)
					}
					defer func() {
						ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
						defer cancel()
						_ = tx.Rollback(ctx)
					}()
					_, err = tx.Exec(t.Context(), query)
					var pgErr *pgconn.PgError
					if !errors.As(err, &pgErr) || pgErr.Code != "42501" {
						t.Errorf("ожидался запрет 42501, получено: %v", err)
					}
				})
			}
		})
	}
}
