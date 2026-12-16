package activities_service_test

import (
	"errors"
	"testing"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_nullable "github.com/poponyas/Tonight/internal/core/nullable"
	core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

type activityEdgeSnapshot struct {
	activities    string
	registrations string
	interests     string
	audit         string
}

func newActivityEdgeEnvironment(t *testing.T) (*core_postgres_pool.Pool, *activities_service.ActivitiesService) {
	t.Helper()
	pool := newTestPool(t)
	if err := resetTestData(t, pool); err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() {
		if err := resetTestData(t, pool); err != nil {
			t.Errorf("cleanup test data: %v", err)
		}
	})
	repository := activities_repository.NewActivitiesRepository(pool)
	return pool, activities_service.NewActivitiesService(repository, avatarURL{})
}

func createEdgeActivity(t *testing.T, service *activities_service.ActivitiesService, organizer activityFixtures, title string, startsAt time.Time) domain.Activity {
	t.Helper()
	activity, err := service.CreateActivity(t.Context(), domain.Activity{
		OrganizerID:  organizer.UserID,
		CategoryID:   organizer.CategoryID,
		CityID:       organizer.CityID,
		Title:        title,
		LocationText: "Тестовое место встречи",
		StartsAt:     startsAt,
		Capacity:     2,
		InterestIDs:  []int64{organizer.InterestID},
	})
	if err != nil {
		t.Fatalf("создание встречи %q: %v", title, err)
	}
	return activity
}

func takeActivityEdgeSnapshot(t *testing.T, pool *core_postgres_pool.Pool) activityEdgeSnapshot {
	t.Helper()
	const query = `
		SELECT (SELECT COALESCE(jsonb_agg(to_jsonb(a) ORDER BY a.id), '[]') FROM activities AS a),
		       (SELECT COALESCE(jsonb_agg(to_jsonb(r) ORDER BY r.id), '[]') FROM registrations AS r),
		       (SELECT COALESCE(jsonb_agg(to_jsonb(ai) ORDER BY ai.activity_id, ai.interest_id), '[]') FROM activity_interests AS ai),
		       (SELECT COALESCE(jsonb_agg(to_jsonb(log) ORDER BY log.id), '[]') FROM audit_log AS log)
	`
	var snapshot activityEdgeSnapshot
	if err := pool.Pool.QueryRow(t.Context(), query).Scan(
		&snapshot.activities, &snapshot.registrations, &snapshot.interests, &snapshot.audit,
	); err != nil {
		t.Fatalf("снимок данных встреч: %v", err)
	}
	return snapshot
}

func TestPatchActivityByOtherUser(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, pool)
	other := createActivityFixtures(t, pool)
	activity := createEdgeActivity(t, service, organizer, "foreign_patch_test", time.Now().UTC().Add(5*time.Hour))
	before := takeActivityEdgeSnapshot(t, pool)
	title := "Чужое изменение"
	_, err := service.PatchActivity(t.Context(), domain.ActivityPatch{
		Title: core_nullable.Nullable[string]{Value: &title, Set: true},
	}, other.UserID, activity.ID)
	if !errors.Is(err, core_errors.ErrActivityForbidden) {
		t.Fatalf("ожидалась ErrActivityForbidden, получено: %v", err)
	}
	if after := takeActivityEdgeSnapshot(t, pool); after != before {
		t.Error("запрещённое редактирование изменило встречу, регистрации, интересы или аудит")
	}
}

func TestOrganizerCannotLeaveActivity(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, pool)
	activity := createEdgeActivity(t, service, organizer, "organizer_leave_test", time.Now().UTC().Add(5*time.Hour))
	before := takeActivityEdgeSnapshot(t, pool)

	err := service.LeaveActivity(t.Context(), activity.ID, organizer.UserID)
	if !errors.Is(err, core_errors.ErrOrganizerCannotLeave) {
		t.Fatalf("ожидалась ErrOrganizerCannotLeave, получено: %v", err)
	}
	if after := takeActivityEdgeSnapshot(t, pool); after != before {
		t.Error("запрещённый выход организатора изменил данные или аудит")
	}
}

func TestJoinCancelledActivity(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, pool)
	participant := createActivityFixtures(t, pool)
	activity := createEdgeActivity(t, service, organizer, "cancelled_join_test", time.Now().UTC().Add(5*time.Hour))
	if err := service.DeleteActivity(t.Context(), organizer.UserID, activity.ID); err != nil {
		t.Fatalf("отмена встречи: %v", err)
	}
	before := takeActivityEdgeSnapshot(t, pool)

	_, err := service.JoinActivity(t.Context(), activity.ID, participant.UserID, true)
	if !errors.Is(err, core_errors.ErrActivityCancelled) {
		t.Fatalf("ожидалась ErrActivityCancelled, получено: %v", err)
	}
	if after := takeActivityEdgeSnapshot(t, pool); after != before {
		t.Error("вступление в отменённую встречу изменило данные или аудит")
	}
}

func TestJoinActivityScheduleConflict(t *testing.T) {
	for _, state := range []domain.RegistrationState{domain.RegistrationConfirmed, domain.RegistrationWaitlisted} {
		t.Run(string(state), func(t *testing.T) {
			pool, service := newActivityEdgeEnvironment(t)
			firstOrganizer := createActivityFixtures(t, pool)
			secondOrganizer := createActivityFixtures(t, pool)
			participant := createActivityFixtures(t, pool)
			startsAt := time.Now().UTC().Add(5 * time.Hour)
			first := createEdgeActivity(t, service, firstOrganizer, "schedule_first", startsAt)
			second := createEdgeActivity(t, service, secondOrganizer, "schedule_second", startsAt.Add(time.Hour))

			if state == domain.RegistrationWaitlisted {
				filler := createActivityFixtures(t, pool)
				if _, err := service.JoinActivity(t.Context(), first.ID, filler.UserID, false); err != nil {
					t.Fatalf("заполнение первой встречи: %v", err)
				}
			}
			registration, err := service.JoinActivity(t.Context(), first.ID, participant.UserID, true)
			if err != nil {
				t.Fatalf("первое участие пользователя: %v", err)
			}
			if registration.State != state {
				t.Fatalf("ожидалось состояние %s, получено %s", state, registration.State)
			}
			before := takeActivityEdgeSnapshot(t, pool)

			_, err = service.JoinActivity(t.Context(), second.ID, participant.UserID, true)
			if !errors.Is(err, core_errors.ErrScheduleConflict) {
				t.Fatalf("ожидалась ErrScheduleConflict, получено: %v", err)
			}
			if after := takeActivityEdgeSnapshot(t, pool); after != before {
				t.Error("отказ из-за пересечения расписания изменил данные или аудит")
			}
		})
	}
}

func TestLeaveWaitlistWithoutPromotion(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	organizer := createActivityFixtures(t, pool)
	participant := createActivityFixtures(t, pool)
	firstWaiting := createActivityFixtures(t, pool)
	secondWaiting := createActivityFixtures(t, pool)
	activity := createEdgeActivity(t, service, organizer, "waitlist_leave_test", time.Now().UTC().Add(5*time.Hour))
	confirmed, err := service.JoinActivity(t.Context(), activity.ID, participant.UserID, false)
	if err != nil || confirmed.State != domain.RegistrationConfirmed {
		t.Fatalf("подготовка confirmed участника: состояние=%s ошибка=%v", confirmed.State, err)
	}
	leaving, err := service.JoinActivity(t.Context(), activity.ID, firstWaiting.UserID, true)
	if err != nil || leaving.State != domain.RegistrationWaitlisted {
		t.Fatalf("подготовка первого ожидающего: состояние=%s ошибка=%v", leaving.State, err)
	}
	tail, err := service.JoinActivity(t.Context(), activity.ID, secondWaiting.UserID, true)
	if err != nil || tail.State != domain.RegistrationWaitlisted {
		t.Fatalf("подготовка второго ожидающего: состояние=%s ошибка=%v", tail.State, err)
	}

	const snapshotQuery = `
		SELECT (SELECT to_jsonb(r) FROM registrations AS r WHERE id = $2),
		       (SELECT jsonb_agg(to_jsonb(r) ORDER BY r.id)
		        FROM registrations AS r WHERE activity_id = $1 AND id <> $2),
		       (SELECT count(*) FROM audit_log)
	`
	var leavingBefore, othersBefore string
	var auditCountBefore int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID, leaving.ID).Scan(
		&leavingBefore, &othersBefore, &auditCountBefore,
	); err != nil {
		t.Fatalf("состояние перед выходом из очереди: %v", err)
	}
	before := takeActivityEdgeSnapshot(t, pool)
	if err := service.LeaveActivity(t.Context(), activity.ID, firstWaiting.UserID); err != nil {
		t.Fatalf("выход из очереди: %v", err)
	}

	var leavingAfter, othersAfter string
	var auditCountAfter int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID, leaving.ID).Scan(
		&leavingAfter, &othersAfter, &auditCountAfter,
	); err != nil {
		t.Fatalf("состояние после выхода из очереди: %v", err)
	}
	if othersAfter != othersBefore {
		t.Error("выход из очереди изменил другие эпизоды или продвинул ожидающего")
	}
	after := takeActivityEdgeSnapshot(t, pool)
	if after.activities != before.activities || after.interests != before.interests {
		t.Error("выход из очереди изменил встречу или её интересы")
	}
	const stateQuery = `
		SELECT EXISTS (
		    SELECT 1 FROM registrations WHERE id = $1 AND activity_id = $2 AND user_id = $3
		      AND state = 'cancelled' AND cancelled_at IS NOT NULL AND cancellation_reason = 'user_left'
		      AND confirmed_at IS NULL AND waitlisted_at = $4 AND cancelled_at >= waitlisted_at
		), (SELECT count(*) FROM registrations WHERE activity_id = $2 AND state = 'confirmed'),
		   (SELECT count(*) FROM registrations WHERE activity_id = $2)
	`
	var cancelledCorrectly bool
	var confirmedCount, totalCount int64
	if err := pool.Pool.QueryRow(t.Context(), stateQuery, leaving.ID, activity.ID, firstWaiting.UserID, leaving.WaitlistedAt).Scan(
		&cancelledCorrectly, &confirmedCount, &totalCount,
	); err != nil {
		t.Fatalf("проверка отменённого ожидания: %v", err)
	}
	if !cancelledCorrectly || confirmedCount != 2 || totalCount != 4 {
		t.Errorf("неверный итог выхода из очереди: отмена=%t confirmed=%d всего=%d", cancelledCorrectly, confirmedCount, totalCount)
	}
	const auditQuery = `
		SELECT count(*) FROM audit_log
		WHERE entity_type = 'registrations' AND entity_id = $1 AND operation = 'UPDATE'
		  AND actor_id = $2 AND occurred_at IS NOT NULL AND old_data = $3 AND new_data = $4
	`
	var validAuditCount int64
	if err := pool.Pool.QueryRow(t.Context(), auditQuery, leaving.ID, firstWaiting.UserID, leavingBefore, leavingAfter).Scan(&validAuditCount); err != nil {
		t.Fatalf("проверка аудита выхода из очереди: %v", err)
	}
	if auditCountAfter-auditCountBefore != 1 || validAuditCount != 1 {
		t.Errorf("ожидалось одно событие выхода из очереди: новых=%d корректных=%d", auditCountAfter-auditCountBefore, validAuditCount)
	}
}
