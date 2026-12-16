package activities_service_test

import (
	"errors"
	"testing"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_nullable "github.com/poponyas/Tonight/internal/core/nullable"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

func TestPatchActivity(t *testing.T) {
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
	aURL := avatarURL{}
	activityRepository := activities_repository.NewActivitiesRepository(pool)
	activityService := activities_service.NewActivitiesService(activityRepository, aURL)
	input := domain.Activity{
		OrganizerID:  organizer.UserID,
		CategoryID:   organizer.CategoryID,
		CityID:       organizer.CityID,
		Title:        "test_activity",
		LocationText: "here",
		StartsAt:     time.Now().UTC().Add(5 * time.Hour),
		Capacity:     3,
		InterestIDs:  []int64{organizer.InterestID},
	}
	activity, err := activityService.CreateActivity(t.Context(), input)
	if err != nil {
		t.Fatalf("create activity: %v", err)
	}

	var newCityID, newInterestID int64
	if err := pool.Pool.QueryRow(t.Context(), `
		INSERT INTO cities (name, region_name, time_zone)
		VALUES ('Другой тестовый город', 'Тестовый регион', 'Europe/Moscow') RETURNING id
	`).Scan(&newCityID); err != nil {
		t.Fatalf("создание нового города: %v", err)
	}
	if err := pool.Pool.QueryRow(t.Context(), `
		INSERT INTO interests (category_id, name, is_active)
		VALUES ($1, 'Новый интерес встречи', true) RETURNING id
	`, organizer.CategoryID).Scan(&newInterestID); err != nil {
		t.Fatalf("создание нового интереса: %v", err)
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
		t.Fatalf("сохранение состояния перед редактированием: %v", err)
	}

	prefix := "patch"
	title := activity.Title + "_" + prefix
	description := "Обновлённое описание встречи"
	locationText := "Новое место встречи"
	startsAt := activity.StartsAt.Add(time.Hour)
	endsAt := startsAt.Add(3 * time.Hour)
	capacity := 5
	interestIDs := []int64{newInterestID}
	patchActivity := domain.ActivityPatch{
		Title:        core_nullable.Nullable[string]{Value: &title, Set: true},
		Description:  core_nullable.Nullable[string]{Value: &description, Set: true},
		LocationText: core_nullable.Nullable[string]{Value: &locationText, Set: true},
		CityID:       core_nullable.Nullable[int64]{Value: &newCityID, Set: true},
		StartsAt:     core_nullable.Nullable[time.Time]{Value: &startsAt, Set: true},
		EndsAt:       core_nullable.Nullable[time.Time]{Value: &endsAt, Set: true},
		Capacity:     core_nullable.Nullable[int]{Value: &capacity, Set: true},
		InterestIDs:  core_nullable.Nullable[[]int64]{Value: &interestIDs, Set: true},
	}

	activityAfterPatch, err := activityService.PatchActivity(t.Context(), patchActivity, activity.OrganizerID, activity.ID)
	if err != nil {
		t.Fatalf("patch activity: %v", err)
	}

	if activityAfterPatch.ID != activity.ID || activityAfterPatch.OrganizerID != organizer.UserID ||
		activityAfterPatch.CategoryID != organizer.CategoryID || activityAfterPatch.CityID != newCityID {
		t.Error("неверные идентификаторы в результате редактирования")
	}
	if activityAfterPatch.Title != title || activityAfterPatch.LocationText != locationText ||
		activityAfterPatch.Description == nil || *activityAfterPatch.Description != description || activityAfterPatch.Capacity != capacity {
		t.Errorf("неверные изменённые поля: %+v", activityAfterPatch)
	}
	if !activityAfterPatch.StartsAt.Equal(startsAt.Truncate(time.Microsecond)) ||
		activityAfterPatch.EndsAt == nil || !activityAfterPatch.EndsAt.Equal(endsAt.Truncate(time.Microsecond)) {
		t.Error("время встречи не соответствует переданному изменению")
	}
	if !activityAfterPatch.CreatedAt.Equal(activity.CreatedAt) || !activityAfterPatch.UpdatedAt.After(activity.UpdatedAt) ||
		activityAfterPatch.CancelledAt != nil || activityAfterPatch.CancellationReason != nil {
		t.Error("неверные служебные поля встречи после редактирования")
	}
	if len(activityAfterPatch.InterestIDs) != 1 || activityAfterPatch.InterestIDs[0] != newInterestID {
		t.Errorf("неверные интересы в результате: %v", activityAfterPatch.InterestIDs)
	}

	const storedQuery = `
		SELECT EXISTS (
		    SELECT 1 FROM activities
		    WHERE id = $1 AND organizer_id = $2 AND category_id = $3 AND city_id = $4
		      AND title = $5 AND description = $6 AND location_text = $7
		      AND starts_at = $8 AND ends_at = $9 AND capacity = $10
		      AND created_at = $11 AND updated_at = $12
		      AND cancelled_at IS NULL AND cancellation_reason IS NULL
		)
	`
	var storedCorrectly bool
	if err := pool.Pool.QueryRow(t.Context(), storedQuery,
		activity.ID, organizer.UserID, organizer.CategoryID, newCityID, title, description,
		locationText, startsAt, endsAt, capacity, activity.CreatedAt, activityAfterPatch.UpdatedAt,
	).Scan(&storedCorrectly); err != nil {
		t.Fatalf("проверка сохранённой встречи: %v", err)
	}
	if !storedCorrectly {
		t.Error("изменённые поля встречи не сохранены в БД")
	}

	const interestsQuery = `
		SELECT count(*), count(*) FILTER (WHERE interest_id = $2)
		FROM activity_interests WHERE activity_id = $1
	`
	var linkCount, newLinkCount int64
	if err := pool.Pool.QueryRow(t.Context(), interestsQuery, activity.ID, newInterestID).Scan(&linkCount, &newLinkCount); err != nil {
		t.Fatalf("проверка связей интересов: %v", err)
	}
	if linkCount != 1 || newLinkCount != 1 {
		t.Errorf("прежний интерес должен замениться новым: всего связей=%d новых=%d", linkCount, newLinkCount)
	}

	var activityAfter, registrationsAfter string
	var auditCountAfter int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID).Scan(
		&activityAfter, &registrationsAfter, &auditCountAfter,
	); err != nil {
		t.Fatalf("чтение состояния после редактирования: %v", err)
	}
	if registrationsAfter != registrationsBefore {
		t.Error("редактирование встречи изменило регистрации участников")
	}
	if auditCountAfter-auditCountBefore != 1 {
		t.Errorf("ожидалась одна новая запись аудита: получено %d", auditCountAfter-auditCountBefore)
	}
	const auditQuery = `
		SELECT count(*) FROM audit_log
		WHERE entity_type = 'activities' AND entity_id = $1
		  AND operation = 'UPDATE' AND actor_id = $2 AND occurred_at IS NOT NULL
		  AND old_data = $3 AND new_data = $4
	`
	var validAuditCount int64
	if err := pool.Pool.QueryRow(t.Context(), auditQuery,
		activity.ID, organizer.UserID, activityBefore, activityAfter,
	).Scan(&validAuditCount); err != nil {
		t.Fatalf("проверка снимков аудита: %v", err)
	}
	if validAuditCount != 1 {
		t.Errorf("ожидалась запись аудита с организатором и точными снимками до/после: %d", validAuditCount)
	}
}

func TestPatchActivityWithParticipant(t *testing.T) {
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
	repository := activities_repository.NewActivitiesRepository(pool)
	service := activities_service.NewActivitiesService(repository, avatarURL{})

	activity, err := service.CreateActivity(t.Context(), domain.Activity{
		OrganizerID:  organizer.UserID,
		CategoryID:   organizer.CategoryID,
		CityID:       organizer.CityID,
		Title:        "patch_with_participants_test",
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

	if confirmed.State != "confirmed" {
		t.Fatal("для теста необходимы confirmed участник")
	}

	var newCityID, newInterestID int64
	if err := pool.Pool.QueryRow(t.Context(), `
		INSERT INTO cities (name, region_name, time_zone)
		VALUES ('Другой тестовый город', 'Тестовый регион', 'Europe/Moscow') RETURNING id
	`).Scan(&newCityID); err != nil {
		t.Fatalf("создание нового города: %v", err)
	}
	if err := pool.Pool.QueryRow(t.Context(), `
		INSERT INTO interests (category_id, name, is_active)
		VALUES ($1, 'Новый интерес встречи', true) RETURNING id
	`, organizer.CategoryID).Scan(&newInterestID); err != nil {
		t.Fatalf("создание нового интереса: %v", err)
	}

	const snapshotQuery = `
		SELECT to_jsonb(a), (
		    SELECT jsonb_agg(to_jsonb(r) ORDER BY r.id)
		    FROM registrations AS r WHERE r.activity_id = a.id
		), (
		    SELECT jsonb_agg(to_jsonb(ai) ORDER BY ai.interest_id)
		    FROM activity_interests AS ai WHERE ai.activity_id = a.id
		), (SELECT count(*) FROM audit_log)
		FROM activities AS a WHERE a.id = $1
	`

	var activityBefore, registrationsBefore, interestsBefore string
	var auditCountBefore int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID).Scan(
		&activityBefore, &registrationsBefore, &interestsBefore, &auditCountBefore,
	); err != nil {
		t.Fatalf("сохранение состояния перед редактированием: %v", err)
	}

	prefix := "patch"
	title := activity.Title + "_" + prefix
	description := "Обновлённое описание встречи"
	locationText := "Новое место встречи"
	startsAt := activity.StartsAt.Add(time.Hour)
	endsAt := startsAt.Add(3 * time.Hour)
	capacity := 5
	interestIDs := []int64{newInterestID}
	patchActivity := domain.ActivityPatch{
		Title:        core_nullable.Nullable[string]{Value: &title, Set: true},
		Description:  core_nullable.Nullable[string]{Value: &description, Set: true},
		LocationText: core_nullable.Nullable[string]{Value: &locationText, Set: true},
		CityID:       core_nullable.Nullable[int64]{Value: &newCityID, Set: true},
		StartsAt:     core_nullable.Nullable[time.Time]{Value: &startsAt, Set: true},
		EndsAt:       core_nullable.Nullable[time.Time]{Value: &endsAt, Set: true},
		Capacity:     core_nullable.Nullable[int]{Value: &capacity, Set: true},
		InterestIDs:  core_nullable.Nullable[[]int64]{Value: &interestIDs, Set: true},
	}

	_, err = service.PatchActivity(t.Context(), patchActivity, activity.OrganizerID, activity.ID)
	if !errors.Is(err, core_errors.ErrActivityHasParticipants) {
		t.Fatalf("ожидалась ErrActivityHasParticipants, получено: %v", err)
	}

	var activityAfter, registrationsAfter, interestsAfter string
	var auditCountAfter int64
	if err := pool.Pool.QueryRow(t.Context(), snapshotQuery, activity.ID).Scan(
		&activityAfter, &registrationsAfter, &interestsAfter, &auditCountAfter,
	); err != nil {
		t.Fatalf("проверка состояния после отката: %v", err)
	}
	if activityAfter != activityBefore {
		t.Error("после отката изменились данные встречи")
	}
	if registrationsAfter != registrationsBefore {
		t.Error("после отката изменились регистрации участников")
	}
	if interestsAfter != interestsBefore {
		t.Error("после отказа изменились связи интересов встречи")
	}
	if auditCountAfter != auditCountBefore {
		t.Errorf("после отката изменилось число записей аудита: до=%d после=%d", auditCountBefore, auditCountAfter)
	}

}
