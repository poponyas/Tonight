package activities_service_test

import (
	"context"
	"errors"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgconn"
	"github.com/poponyas/Tonight/internal/core/domain"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

func TestCancelActivity(t *testing.T) {
	pool := newTestPool(t)
	if err := resetTestData(t, pool); err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() {
		if err := resetTestData(t, pool); err != nil {
			t.Errorf("cleanup test data: %v", err)
		}
	})

	fixtureOrg := createActivityFixtures(t, pool)
	fixtureUs1 := createActivityFixtures(t, pool)
	fixtureUs2 := createActivityFixtures(t, pool)

	aURL := avatarURL{}
	activityRepository := activities_repository.NewActivitiesRepository(pool)
	activityService := activities_service.NewActivitiesService(activityRepository, aURL)

	input := domain.Activity{
		OrganizerID:  fixtureOrg.UserID,
		CategoryID:   fixtureOrg.CategoryID,
		CityID:       fixtureOrg.CityID,
		Title:        "test_activity",
		LocationText: "here",
		StartsAt:     time.Now().UTC().Add(5 * time.Hour),
		Capacity:     2,
		InterestIDs:  []int64{fixtureOrg.InterestID},
	}

	activity, err := activityService.CreateActivity(
		t.Context(),
		input,
	)

	if err != nil {
		t.Fatalf("создание встречи: %v", err)
	}

	registrationUs1, err := activityService.JoinActivity(t.Context(), activity.ID, fixtureUs1.UserID, false)
	if err != nil {
		t.Fatalf("вхождение в незаполненную группу: %v", err)
	}

	if registrationUs1.ConfirmedAt == nil || registrationUs1.State != "confirmed" {
		t.Errorf("участник 1 не смог войти в группу: %v", err)
	}

	registrationUs2, err := activityService.JoinActivity(t.Context(), activity.ID, fixtureUs2.UserID, true)
	if err != nil {
		t.Fatalf("вхождение в очередь: %v", err)
	}

	if registrationUs2.State != "waitlisted" || registrationUs2.WaitlistedAt == nil {
		t.Error("должен быть в листе ожидания")
	}

	var countAuditLogs int64
	if err := pool.Pool.QueryRow(t.Context(), `SELECT count(*) FROM audit_log`).Scan(&countAuditLogs); err != nil {
		t.Fatalf("подсчёт записей аудита перед отменой: %v", err)
	}

	if err := activityService.DeleteActivity(t.Context(), fixtureOrg.UserID, activity.ID); err != nil {
		t.Fatalf("отмена встречи организатором: %v", err)
	}

	const activityQuery = `
		SELECT EXISTS (
			SELECT 1 FROM activities
			WHERE id = $1 AND cancelled_at IS NOT NULL
			  AND cancellation_reason = 'organizer_cancelled'
		)
	`
	var activityCancelled bool
	if err := pool.Pool.QueryRow(t.Context(), activityQuery, activity.ID).Scan(&activityCancelled); err != nil {
		t.Fatalf("проверка отменённой встречи: %v", err)
	}
	if !activityCancelled {
		t.Error("встреча должна сохраниться с временем и причиной отмены organizer_cancelled")
	}

	const registrationsQuery = `
		SELECT count(*), count(*) FILTER (
			WHERE state = 'cancelled' AND cancelled_at IS NOT NULL
			  AND cancellation_reason = 'activity_cancelled'
		)
		FROM registrations
		WHERE activity_id = $1
	`
	var registrationCount, cancelledCount int64
	if err := pool.Pool.QueryRow(t.Context(), registrationsQuery, activity.ID).Scan(
		&registrationCount, &cancelledCount,
	); err != nil {
		t.Fatalf("проверка отменённых регистраций: %v", err)
	}
	if registrationCount != 3 || cancelledCount != 3 {
		t.Errorf("ожидались три сохранённые отменённые регистрации с временем и причиной: всего=%d корректных=%d",
			registrationCount, cancelledCount)
	}

	const noActiveRegistrationsQuery = `
		SELECT NOT EXISTS (
			SELECT 1 FROM registrations
			WHERE activity_id = $1 AND state IN ('confirmed', 'waitlisted')
		)
	`
	var noActiveRegistrations bool
	if err := pool.Pool.QueryRow(t.Context(), noActiveRegistrationsQuery, activity.ID).Scan(&noActiveRegistrations); err != nil {
		t.Fatalf("проверка отсутствия действующих регистраций: %v", err)
	}
	if !noActiveRegistrations {
		t.Error("после отмены остались confirmed или waitlisted регистрации")
	}

	const auditQuery = `
		SELECT count(*),
		       count(*) FILTER (
		           WHERE operation = 'UPDATE' AND actor_id = $2
		             AND occurred_at IS NOT NULL
		             AND old_data IS NOT NULL AND new_data IS NOT NULL
		             AND entity_type = 'activities' AND entity_id = $1
		             AND old_data->>'cancelled_at' IS NULL
		             AND new_data = (
		                 SELECT to_jsonb(a) FROM activities AS a WHERE a.id = $1
		             )
		       ),
		       count(*) FILTER (
		           WHERE operation = 'UPDATE' AND actor_id = $2
		             AND occurred_at IS NOT NULL
		             AND old_data IS NOT NULL AND new_data IS NOT NULL
		             AND entity_type = 'registrations'
		             AND old_data->>'state' IN ('confirmed', 'waitlisted')
		             AND old_data->>'cancelled_at' IS NULL
		             AND new_data = (
		                 SELECT to_jsonb(r) FROM registrations AS r
		                 WHERE r.id = audit_log.entity_id AND r.activity_id = $1
		             )
		       )
		FROM audit_log
	`
	var auditCountAfter, activityAuditCount, registrationAuditCount int64
	if err := pool.Pool.QueryRow(t.Context(), auditQuery, activity.ID, fixtureOrg.UserID).Scan(
		&auditCountAfter, &activityAuditCount, &registrationAuditCount,
	); err != nil {
		t.Fatalf("проверка аудита отмены: %v", err)
	}
	if auditCountAfter-countAuditLogs != 4 || activityAuditCount != 1 || registrationAuditCount != 3 {
		t.Errorf("неверный аудит отмены: новых=%d изменений встречи=%d изменений регистраций=%d",
			auditCountAfter-countAuditLogs, activityAuditCount, registrationAuditCount)
	}
}

func TestCancelActivityRollback(t *testing.T) {
	pool := newTestPool(t)
	if err := resetTestData(t, pool); err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() {
		if err := resetTestData(t, pool); err != nil {
			t.Errorf("cleanup test data: %v", err)
		}
	})

	organizer := createActivityFixtures(t, pool)
	participant := createActivityFixtures(t, pool)
	waiting := createActivityFixtures(t, pool)
	repository := activities_repository.NewActivitiesRepository(pool)
	service := activities_service.NewActivitiesService(repository, avatarURL{})

	activity, err := service.CreateActivity(t.Context(), domain.Activity{
		OrganizerID:  organizer.UserID,
		CategoryID:   organizer.CategoryID,
		CityID:       organizer.CityID,
		Title:        "cancel_rollback_test",
		LocationText: "here",
		StartsAt:     time.Now().UTC().Add(5 * time.Hour),
		Capacity:     2,
		InterestIDs:  []int64{organizer.InterestID},
	})
	if err != nil {
		t.Fatalf("создание встречи: %v", err)
	}
	confirmed, err := service.JoinActivity(t.Context(), activity.ID, participant.UserID, false)
	if err != nil {
		t.Fatalf("вступление участника: %v", err)
	}
	waitlisted, err := service.JoinActivity(t.Context(), activity.ID, waiting.UserID, true)
	if err != nil {
		t.Fatalf("вступление в очередь: %v", err)
	}
	if confirmed.State != "confirmed" || waitlisted.State != "waitlisted" {
		t.Fatal("для теста необходимы confirmed и waitlisted участники")
	}

	const snapshotQuery = `
		SELECT to_jsonb(a), (
		    SELECT jsonb_agg(to_jsonb(r) ORDER BY r.id)
		    FROM registrations AS r WHERE r.activity_id = a.id
		), (SELECT count(*) FROM audit_log)
		FROM activities AS a WHERE a.id = $1
	`
	var activityBefore, registrationsBefore string
	var auditCountBefore int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID).Scan(
		&activityBefore, &registrationsBefore, &auditCountBefore,
	); err != nil {
		t.Fatalf("сохранение состояния перед отменой: %v", err)
	}

	const dropTrigger = `
		DROP TRIGGER IF EXISTS test_reject_registration_cancellation ON registrations;
		DROP FUNCTION IF EXISTS test_reject_registration_cancellation();
	`
	t.Cleanup(func() {
		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		if _, err := pool.Pool.Exec(ctx, dropTrigger); err != nil {
			t.Errorf("удаление тестового триггера отмены: %v", err)
		}
	})

	const createTrigger = `
		CREATE FUNCTION test_reject_registration_cancellation()
		RETURNS TRIGGER
		LANGUAGE plpgsql AS $$
		BEGIN
			IF OLD.state IN ('confirmed', 'waitlisted') AND NEW.state = 'cancelled'
			   AND EXISTS (
			       SELECT 1 FROM activities AS a
			       WHERE a.id = NEW.activity_id AND a.cancelled_at IS NOT NULL
			   ) THEN
				RAISE EXCEPTION 'forced registration cancellation failure';
			END IF;
			RETURN NEW;
		END;
		$$;

		CREATE TRIGGER test_reject_registration_cancellation
		BEFORE UPDATE ON registrations
		FOR EACH ROW
		EXECUTE FUNCTION test_reject_registration_cancellation();
	`
	if _, err := pool.Pool.Exec(t.Context(), createTrigger); err != nil {
		t.Fatalf("установка тестового триггера отмены: %v", err)
	}

	err = service.DeleteActivity(t.Context(), organizer.UserID, activity.ID)
	if err == nil {
		t.Fatal("ожидалась ошибка отмены регистраций")
	}
	var pgErr *pgconn.PgError
	if !errors.As(err, &pgErr) {
		t.Fatalf("ожидалась ошибка PostgreSQL, получено: %v", err)
	}
	if pgErr.Code != "P0001" || pgErr.Message != "forced registration cancellation failure" {
		t.Fatalf("неожиданная ошибка PostgreSQL: %v", pgErr)
	}

	var activityAfter, registrationsAfter string
	var auditCountAfter int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID).Scan(
		&activityAfter, &registrationsAfter, &auditCountAfter,
	); err != nil {
		t.Fatalf("проверка состояния после отката: %v", err)
	}
	if activityAfter != activityBefore {
		t.Error("после отката изменились данные встречи")
	}
	if registrationsAfter != registrationsBefore {
		t.Error("после отката изменились регистрации участников")
	}
	if auditCountAfter != auditCountBefore {
		t.Errorf("после отката изменилось число записей аудита: до=%d после=%d", auditCountBefore, auditCountAfter)
	}
}
