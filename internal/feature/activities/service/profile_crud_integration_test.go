package activities_service_test

import (
	"errors"
	"reflect"
	"strings"
	"testing"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	profile_repository "github.com/poponyas/Tonight/internal/feature/profile/repository"
)

func TestProfileReadAndPatch(t *testing.T) {
	pool, _ := newActivityEdgeEnvironment(t)
	user := createActivityFixtures(t, pool)
	otherCity := createActivityFixtures(t, pool)
	repository := profile_repository.NewProfileRepository(pool)
	profile, city, err := repository.GetProfile(t.Context(), user.UserID)
	if err != nil {
		t.Fatal(err)
	}
	if profile.UserID != user.UserID || profile.CityID != user.CityID || city.ID != user.CityID || city.Name != "Тестовый город" || profile.Bio != nil || len(profile.Interests) != 0 {
		t.Errorf("неверный профиль без интересов: %+v, %+v", profile, city)
	}
	name, bio := "Новое имя", "Описание профиля"
	updated, newCity, err := repository.PatchProfile(t.Context(), profile_repository.PatchProfileParams{
		UserID: user.UserID, DisplayName: &name, CityID: &otherCity.CityID, Bio: &bio, BioSet: true,
	})
	if err != nil {
		t.Fatal(err)
	}
	if updated.DisplayName != name || updated.CityID != otherCity.CityID || newCity.ID != otherCity.CityID || updated.Bio == nil || *updated.Bio != bio || !updated.UpdatedAt.After(profile.UpdatedAt) {
		t.Errorf("изменённый профиль не соответствует запросу: %+v, %+v", updated, newCity)
	}
	stored, _, err := repository.GetOtherProfile(t.Context(), user.UserID)
	if err != nil || !reflect.DeepEqual(stored, updated) {
		t.Errorf("чужой профиль не отражает сохранённые изменения: %+v, %v", stored, err)
	}
	name = "Ещё одно имя"
	kept, _, err := repository.PatchProfile(t.Context(), profile_repository.PatchProfileParams{UserID: user.UserID, DisplayName: &name})
	if err != nil || kept.Bio == nil || *kept.Bio != bio || kept.CityID != otherCity.CityID {
		t.Fatalf("непереданные поля должны сохраняться: %+v, %v", kept, err)
	}
	cleared, _, err := repository.PatchProfile(t.Context(), profile_repository.PatchProfileParams{UserID: user.UserID, BioSet: true})
	if err != nil || cleared.Bio != nil || cleared.DisplayName != name {
		t.Fatalf("явный NULL должен очистить bio: %+v, %v", cleared, err)
	}
	missingCity := int64(-1)
	_, _, err = repository.PatchProfile(t.Context(), profile_repository.PatchProfileParams{UserID: user.UserID, CityID: &missingCity})
	if !errors.Is(err, core_errors.ErrInvalidCity) {
		t.Fatalf("ожидалась ErrInvalidCity, получено %v", err)
	}
	afterFailure, _, err := repository.GetProfile(t.Context(), user.UserID)
	if err != nil || !reflect.DeepEqual(afterFailure, cleared) {
		t.Error("ошибка города изменила профиль")
	}
	_, _, err = repository.GetOtherProfile(t.Context(), uuid.New())
	if !errors.Is(err, core_errors.ErrNoRows) {
		t.Errorf("несуществующий профиль должен вернуть ErrNoRows: %v", err)
	}
}

func TestProfileInterestsAndAvatarKey(t *testing.T) {
	pool, _ := newActivityEdgeEnvironment(t)
	user := createActivityFixtures(t, pool)
	other := createActivityFixtures(t, pool)
	repository := profile_repository.NewProfileRepository(pool)
	selected, err := repository.UpdateInterests(t.Context(), user.UserID, []int64{user.InterestID})
	if err != nil || len(selected) != 1 || selected[0].ID != user.InterestID {
		t.Fatalf("выбор первого интереса: %+v, %v", selected, err)
	}
	selected, err = repository.UpdateInterests(t.Context(), user.UserID, []int64{other.InterestID})
	if err != nil || len(selected) != 1 || selected[0].ID != other.InterestID {
		t.Fatalf("замена интереса: %+v, %v", selected, err)
	}
	profile, _, err := repository.GetProfile(t.Context(), user.UserID)
	if err != nil || len(profile.Interests) != 1 || profile.Interests[0].ID != other.InterestID {
		t.Fatalf("интересы не сохранились: %+v, %v", profile, err)
	}
	_, err = repository.UpdateInterests(t.Context(), user.UserID, []int64{user.InterestID, -1})
	if !errors.Is(err, core_errors.ErrInvalidInterests) {
		t.Fatalf("ожидалась ErrInvalidInterests: %v", err)
	}
	afterFailure, _, err := repository.GetProfile(t.Context(), user.UserID)
	if err != nil || !reflect.DeepEqual(afterFailure, profile) {
		t.Fatal("ошибка выбора интересов частично изменила профиль")
	}
	firstKey, secondKey := "avatars/test/first.jpg", "avatars/test/second.jpg"
	old, err := repository.UpdateAvatar(t.Context(), user.UserID, &firstKey)
	if err != nil || old != nil {
		t.Fatalf("первый ключ должен заменить NULL: %v, %v", old, err)
	}
	old, err = repository.UpdateAvatar(t.Context(), user.UserID, &secondKey)
	if err != nil || old == nil || *old != firstKey {
		t.Fatalf("замена должна вернуть прежний ключ: %v, %v", old, err)
	}
	stored, _, err := repository.GetProfile(t.Context(), user.UserID)
	if err != nil || stored.AvatarObjectKey == nil || *stored.AvatarObjectKey != secondKey {
		t.Fatal("новый ключ аватара не сохранился")
	}
	old, err = repository.UpdateAvatar(t.Context(), user.UserID, nil)
	if err != nil || old == nil || *old != secondKey {
		t.Fatalf("очистка должна вернуть прежний ключ: %v, %v", old, err)
	}
	stored, _, err = repository.GetProfile(t.Context(), user.UserID)
	if err != nil || stored.AvatarObjectKey != nil {
		t.Fatal("ключ аватара не очищен")
	}
}

func TestDeleteProfileCancelsActivitiesAndPromotesQueue(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	user := createActivityFixtures(t, pool)
	participant := createActivityFixtures(t, pool)
	waiting := createActivityFixtures(t, pool)
	otherOrganizer := createActivityFixtures(t, pool)
	thirdOrganizer := createActivityFixtures(t, pool)
	repository := profile_repository.NewProfileRepository(pool)
	start := time.Now().UTC().Add(5 * time.Hour)
	owned := createEdgeActivity(t, service, user, "deleted_owner", start)
	joined := createEdgeActivity(t, service, otherOrganizer, "deleted_participant", start.Add(4*time.Hour))
	queued := createEdgeActivity(t, service, thirdOrganizer, "deleted_waiting", start.Add(8*time.Hour))
	for _, join := range []struct {
		activityID int64
		userID     uuid.UUID
		wait       bool
	}{
		{owned.ID, participant.UserID, false}, {owned.ID, waiting.UserID, true},
		{joined.ID, user.UserID, false}, {joined.ID, waiting.UserID, true},
		{queued.ID, participant.UserID, false}, {queued.ID, user.UserID, true},
	} {
		if _, err := service.JoinActivity(t.Context(), join.activityID, join.userID, join.wait); err != nil {
			t.Fatalf("подготовка участия перед удалением: %v", err)
		}
	}
	if _, err := repository.UpdateInterests(t.Context(), user.UserID, []int64{user.InterestID}); err != nil {
		t.Fatal(err)
	}
	key := "avatars/deleted-user/photo.jpg"
	if _, err := repository.UpdateAvatar(t.Context(), user.UserID, &key); err != nil {
		t.Fatal(err)
	}
	if _, err := pool.Pool.Exec(t.Context(), `INSERT INTO auth_sessions (user_id, token_hash, created_at, expires_at) VALUES ($1, $2, clock_timestamp(), clock_timestamp() + INTERVAL '1 day')`, user.UserID, strings.Repeat("a", 64)); err != nil {
		t.Fatal(err)
	}
	var auditBefore int64
	if err := pool.Pool.QueryRow(t.Context(), `SELECT count(*) FROM audit_log`).Scan(&auditBefore); err != nil {
		t.Fatal(err)
	}
	oldKey, err := repository.DeleteProfile(t.Context(), user.UserID, func(data domain.LeaveActivityData) (bool, error) {
		return data.CanPromoteWaitlistHead(time.Now()), nil
	})
	if err != nil || oldKey == nil || *oldKey != key {
		t.Fatalf("удаление аккаунта и возврат ключа: %v, %v", oldKey, err)
	}
	const query = `
		SELECT EXISTS (SELECT 1 FROM users WHERE id = $1 AND deleted_at IS NOT NULL AND email IS NULL AND password_hash IS NULL),
		       NOT EXISTS (SELECT 1 FROM profiles WHERE user_id = $1),
		       NOT EXISTS (SELECT 1 FROM user_interests WHERE user_id = $1),
		       EXISTS (SELECT 1 FROM auth_sessions WHERE user_id = $1 AND revoked_at IS NOT NULL),
		       EXISTS (SELECT 1 FROM activities WHERE id = $2 AND cancelled_at IS NOT NULL AND cancellation_reason = 'account_deleted' AND title = 'Встреча удалённого пользователя' AND description IS NULL AND location_text = 'Место удалено'),
		       (SELECT count(*) FROM registrations WHERE activity_id = $2 AND state = 'cancelled' AND cancellation_reason = 'activity_cancelled'),
		       (SELECT count(*) FROM registrations WHERE activity_id IN ($3, $4) AND user_id = $1 AND state = 'cancelled' AND cancellation_reason = 'account_deleted'),
		       EXISTS (SELECT 1 FROM registrations WHERE activity_id = $3 AND user_id = $5 AND state = 'confirmed' AND confirmed_at IS NOT NULL AND waitlisted_at IS NOT NULL),
		       EXISTS (SELECT 1 FROM registrations WHERE activity_id = $4 AND user_id = $6 AND state = 'confirmed'),
		       (SELECT count(*) FROM registrations), (SELECT count(*) FROM audit_log),
		       (SELECT count(*) FROM audit_log WHERE operation = 'UPDATE' AND actor_id = $1)
	`
	var anonymized, noProfile, noInterests, revoked, ownedCancelled, promoted, otherConfirmed bool
	var ownedCancelledCount, leftCount, registrationCount, auditAfter, updateCount int64
	if err := pool.Pool.QueryRow(t.Context(), query, user.UserID, owned.ID, joined.ID, queued.ID, waiting.UserID, participant.UserID).Scan(
		&anonymized, &noProfile, &noInterests, &revoked, &ownedCancelled, &ownedCancelledCount,
		&leftCount, &promoted, &otherConfirmed, &registrationCount, &auditAfter, &updateCount,
	); err != nil {
		t.Fatal(err)
	}
	if !anonymized || !noProfile || !noInterests || !revoked || !ownedCancelled || !promoted || !otherConfirmed || ownedCancelledCount != 3 || leftCount != 2 || registrationCount != 9 || auditAfter-auditBefore != 8 || updateCount != 8 {
		t.Errorf("неверное удаление: анонимизация=%t профиль удалён=%t интересы удалены=%t сессия отозвана=%t своя встреча отменена=%t её отменённые эпизоды=%d выходы=%d продвижение=%t другой участник сохранён=%t история=%d аудит=%d UPDATE=%d",
			anonymized, noProfile, noInterests, revoked, ownedCancelled, ownedCancelledCount, leftCount, promoted, otherConfirmed, registrationCount, auditAfter-auditBefore, updateCount)
	}
	_, _, err = repository.GetOtherProfile(t.Context(), user.UserID)
	if !errors.Is(err, core_errors.ErrNoRows) {
		t.Errorf("удалённый профиль должен исчезнуть из чтения: %v", err)
	}
}
