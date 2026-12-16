package activities_service_test

import (
	"testing"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

func TestLeaveActivityAndPushQueue(t *testing.T) {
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
	firstWaiting := createActivityFixtures(t, pool)
	secondWaiting := createActivityFixtures(t, pool)
	repository := activities_repository.NewActivitiesRepository(pool)
	service := activities_service.NewActivitiesService(repository, avatarURL{})

	activity, err := service.CreateActivity(t.Context(), domain.Activity{
		OrganizerID:  organizer.UserID,
		CategoryID:   organizer.CategoryID,
		CityID:       organizer.CityID,
		Title:        "leave_and_promote_test",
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
	if confirmed.State != domain.RegistrationConfirmed || confirmed.ConfirmedAt == nil {
		t.Fatal("участник должен занять последнее свободное место")
	}
	firstWaitlisted, err := service.JoinActivity(t.Context(), activity.ID, firstWaiting.UserID, true)
	if err != nil {
		t.Fatalf("вступление первого ожидающего: %v", err)
	}
	secondWaitlisted, err := service.JoinActivity(t.Context(), activity.ID, secondWaiting.UserID, true)
	if err != nil {
		t.Fatalf("вступление второго ожидающего: %v", err)
	}
	if firstWaitlisted.State != domain.RegistrationWaitlisted || firstWaitlisted.WaitlistedAt == nil ||
		secondWaitlisted.State != domain.RegistrationWaitlisted || secondWaitlisted.WaitlistedAt == nil {
		t.Fatal("оба пользователя должны находиться в очереди")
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
		t.Fatalf("снимок перед выходом: %v", err)
	}
	const registrationSnapshotsQuery = `
		SELECT (SELECT to_jsonb(r) FROM registrations AS r WHERE id = $1),
		       (SELECT to_jsonb(r) FROM registrations AS r WHERE id = $2),
		       (SELECT to_jsonb(r) FROM registrations AS r WHERE id = $3)
	`
	var leavingBefore, headBefore, tailBefore string
	if err := pool.Pool.QueryRow(t.Context(), registrationSnapshotsQuery,
		confirmed.ID, firstWaitlisted.ID, secondWaitlisted.ID,
	).Scan(&leavingBefore, &headBefore, &tailBefore); err != nil {
		t.Fatalf("снимки эпизодов до выхода: %v", err)
	}

	if err := service.LeaveActivity(t.Context(), activity.ID, participant.UserID); err != nil {
		t.Fatalf("выход подтверждённого участника: %v", err)
	}

	const participationQuery = `
		SELECT count(*), count(*) FILTER (WHERE state = 'confirmed'),
		       EXISTS (
		           SELECT 1 FROM registrations
		           WHERE id = $2 AND activity_id = $1 AND user_id = $3
		             AND state = 'cancelled' AND cancelled_at IS NOT NULL
		             AND cancellation_reason = 'user_left' AND confirmed_at = $4
		             AND cancelled_at >= confirmed_at
		       ),
		       EXISTS (
		           SELECT 1 FROM registrations
		           WHERE id = $5 AND activity_id = $1 AND user_id = $6
		             AND state = 'confirmed' AND confirmed_at IS NOT NULL
		             AND waitlisted_at = $7 AND confirmed_at >= waitlisted_at
		             AND cancelled_at IS NULL AND cancellation_reason IS NULL
		       ),
		       EXISTS (
		           SELECT 1 FROM registrations AS r
		           WHERE id = $8 AND activity_id = $1 AND to_jsonb(r) = $9
		       ),
		       EXISTS (
		           SELECT 1 FROM registrations
		           WHERE activity_id = $1 AND user_id = $10 AND state = 'confirmed'
		       )
		FROM registrations WHERE activity_id = $1
	`
	var totalCount, confirmedCount int64
	var leavingCancelled, headPromoted, tailUnchanged, organizerConfirmed bool
	if err := pool.Pool.QueryRow(t.Context(), participationQuery,
		activity.ID, confirmed.ID, participant.UserID, confirmed.ConfirmedAt,
		firstWaitlisted.ID, firstWaiting.UserID, firstWaitlisted.WaitlistedAt,
		secondWaitlisted.ID, tailBefore, organizer.UserID,
	).Scan(&totalCount, &confirmedCount, &leavingCancelled, &headPromoted, &tailUnchanged, &organizerConfirmed); err != nil {
		t.Fatalf("проверка выхода и продвижения: %v", err)
	}
	if totalCount != 4 || confirmedCount != 2 || !leavingCancelled || !headPromoted || !tailUnchanged || !organizerConfirmed {
		t.Errorf("неверный итог выхода: всего=%d confirmed=%d выход=%t продвижение=%t второй без изменений=%t организатор=%t",
			totalCount, confirmedCount, leavingCancelled, headPromoted, tailUnchanged, organizerConfirmed)
	}

	var activityAfter, registrationsAfter string
	var auditCountAfter int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID).Scan(
		&activityAfter, &registrationsAfter, &auditCountAfter,
	); err != nil {
		t.Fatalf("снимок после выхода: %v", err)
	}
	if activityAfter != activityBefore {
		t.Error("выход участника изменил саму встречу")
	}
	if registrationsAfter == registrationsBefore {
		t.Error("выход и продвижение не изменили регистрации")
	}
	if auditCountAfter-auditCountBefore != 2 {
		t.Errorf("ожидались две новые записи аудита, получено: %d", auditCountAfter-auditCountBefore)
	}
	const auditQuery = `
		SELECT count(*) FROM audit_log
		WHERE entity_type = 'registrations' AND entity_id IN ($1, $2)
		  AND operation = 'UPDATE' AND actor_id = $3 AND occurred_at IS NOT NULL
		  AND ((entity_id = $1 AND old_data = $4) OR (entity_id = $2 AND old_data = $5))
		  AND new_data = (
		      SELECT to_jsonb(r) FROM registrations AS r WHERE r.id = audit_log.entity_id
		  )
	`
	var validAuditCount int64
	if err := pool.Pool.QueryRow(t.Context(), auditQuery,
		confirmed.ID, firstWaitlisted.ID, participant.UserID, leavingBefore, headBefore,
	).Scan(&validAuditCount); err != nil {
		t.Fatalf("проверка аудита выхода: %v", err)
	}
	if validAuditCount != 2 {
		t.Errorf("ожидались два события с автором выхода и точными снимками: %d", validAuditCount)
	}

	if err := service.LeaveActivity(t.Context(), activity.ID, participant.UserID); err != nil {
		t.Fatalf("повторный выход: %v", err)
	}
	var activityAfterRepeat, registrationsAfterRepeat string
	var auditCountAfterRepeat int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID).Scan(
		&activityAfterRepeat, &registrationsAfterRepeat, &auditCountAfterRepeat,
	); err != nil {
		t.Fatalf("снимок после повторного выхода: %v", err)
	}
	if activityAfterRepeat != activityAfter || registrationsAfterRepeat != registrationsAfter || auditCountAfterRepeat != auditCountAfter {
		t.Error("повторный выход изменил встречу, регистрации или количество событий аудита")
	}
}
