package activities_service_test

import (
	"errors"
	"reflect"
	"testing"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
)

func TestActivityReadListsAndParticipants(t *testing.T) {
	pool, service := newActivityEdgeEnvironment(t)
	repository := activities_repository.NewActivitiesRepository(pool)
	organizer := createActivityFixtures(t, pool)
	reader := createActivityFixtures(t, pool)
	filler := createActivityFixtures(t, pool)
	otherOrganizer := createActivityFixtures(t, pool)
	base := time.Now().UTC().Add(5 * time.Hour)
	first := createEdgeActivity(t, service, organizer, "Поход 100%", base)
	second := createEdgeActivity(t, service, organizer, "Поход 100x", base.Add(4*time.Hour))
	cancelled := createEdgeActivity(t, service, organizer, "Отменённая", base.Add(8*time.Hour))
	foreign := createEdgeActivity(t, service, otherOrganizer, "Другой город", base.Add(12*time.Hour))
	available := createEdgeActivity(t, service, organizer, "Свободная", base.Add(16*time.Hour))
	if err := service.DeleteActivity(t.Context(), organizer.UserID, cancelled.ID); err != nil {
		t.Fatal(err)
	}

	before := takeActivityEdgeSnapshot(t, pool)
	details, err := repository.GetActivity(t.Context(), first.ID, reader.UserID)
	if err != nil {
		t.Fatal(err)
	}
	if details.ID != first.ID || details.Title != first.Title || details.CityName != "Тестовый город" || details.CategoryName == "" ||
		len(details.Interests) != 1 || details.Interests[0].ID != organizer.InterestID ||
		details.ConfirmedCount != 1 || details.AvailablePlaces != 1 || details.ActivityAvailableState != nil {
		t.Errorf("неверная карточка для постороннего: %+v", details)
	}
	_, err = repository.GetActivity(t.Context(), -1, reader.UserID)
	if !errors.Is(err, core_errors.ErrActivityNotFound) {
		t.Errorf("отсутствующая встреча должна вернуть ErrActivityNotFound: %v", err)
	}
	cancelledDetails, err := repository.GetActivity(t.Context(), cancelled.ID, reader.UserID)
	if err != nil || cancelledDetails.CancelledAt == nil || cancelledDetails.ConfirmedCount != 0 || cancelledDetails.AvailablePlaces != 2 {
		t.Errorf("отменённая карточка с нулём confirmed должна читаться: %+v, %v", cancelledDetails, err)
	}
	query := domain.ActivitiesQuery{CityID: &organizer.CityID, Sort: "starts_at", Limit: 20}
	items, err := repository.GetActivities(t.Context(), query)
	if err != nil {
		t.Fatal(err)
	}
	assertActivityIDs(t, items, []int64{first.ID, second.ID, available.ID})
	query.Limit, query.Offset = 1, 1
	page, err := repository.GetActivities(t.Context(), query)
	if err != nil {
		t.Fatal(err)
	}
	assertActivityIDs(t, page, []int64{second.ID})
	query.Limit, query.Offset, query.Search = 20, 0, "100%"
	query.CategoryID, query.InterestID = &organizer.CategoryID, &organizer.InterestID
	from, to := base.Add(-time.Hour), base.Add(3*time.Hour)
	query.StartsFrom, query.StartsTo = &from, &to
	filtered, err := repository.GetActivities(t.Context(), query)
	if err != nil {
		t.Fatal(err)
	}
	assertActivityIDs(t, filtered, []int64{first.ID})
	if after := takeActivityEdgeSnapshot(t, pool); after != before {
		t.Error("чтение карточек и списка изменило данные или аудит")
	}

	for _, join := range []struct {
		activityID int64
		fixture    activityFixtures
		wait       bool
	}{
		{first.ID, reader, false}, {first.ID, otherOrganizer, true},
		{second.ID, filler, false}, {second.ID, reader, true},
	} {
		if _, err := service.JoinActivity(t.Context(), join.activityID, join.fixture.UserID, join.wait); err != nil {
			t.Fatal(err)
		}
	}
	details, err = repository.GetActivity(t.Context(), first.ID, reader.UserID)
	if err != nil || details.ActivityAvailableState == nil || *details.ActivityAvailableState != "confirmed" || details.ConfirmedCount != 2 || details.AvailablePlaces != 0 {
		t.Errorf("неверная карточка confirmed участника: %+v, %v", details, err)
	}
	waitingDetails, err := repository.GetActivity(t.Context(), first.ID, otherOrganizer.UserID)
	if err != nil || waitingDetails.ActivityAvailableState == nil || *waitingDetails.ActivityAvailableState != "waitlisted" {
		t.Errorf("неверная карточка ожидающего: %+v, %v", waitingDetails, err)
	}
	participants, err := repository.GetParticipants(t.Context(), first.ID, domain.ActivityParticipantsQuery{Limit: 20})
	if err != nil || len(participants) != 2 || participants[0].UserID != organizer.UserID || participants[1].UserID != reader.UserID || participants[1].DisplayName != "Тестовый организатор" {
		t.Fatalf("список должен содержать только confirmed в порядке подтверждения: %+v, %v", participants, err)
	}
	participantPage, err := repository.GetParticipants(t.Context(), first.ID, domain.ActivityParticipantsQuery{Limit: 1, Offset: 1})
	if err != nil || len(participantPage) != 1 || participantPage[0].UserID != reader.UserID {
		t.Errorf("неверная страница участников: %+v, %v", participantPage, err)
	}
	_, err = repository.GetParticipants(t.Context(), -1, domain.ActivityParticipantsQuery{Limit: 20})
	if !errors.Is(err, core_errors.ErrActivityNotFound) {
		t.Errorf("ожидалась ErrActivityNotFound для участников: %v", err)
	}
	for _, tc := range []struct {
		scope string
		ids   []int64
	}{
		{"confirmed", []int64{first.ID}}, {"waitlisted", []int64{second.ID}}, {"organized", []int64{}}, {"history", []int64{}},
	} {
		items, err := repository.GetMyActivities(t.Context(), reader.UserID, domain.MyActivitiesQuery{Scope: tc.scope, Limit: 20})
		if err != nil {
			t.Fatal(err)
		}
		assertActivityIDs(t, items, tc.ids)
	}
	organized, err := repository.GetMyActivities(t.Context(), organizer.UserID, domain.MyActivitiesQuery{Scope: "organized", Limit: 20})
	if err != nil {
		t.Fatal(err)
	}
	assertActivityIDs(t, organized, []int64{first.ID, second.ID, available.ID})
	future, err := repository.GetFutureActivities(t.Context(), reader.UserID, domain.FutureActivitiesQuery{CityID: organizer.CityID, TimeFrom: base.Add(-time.Hour), Limit: 20})
	if err != nil {
		t.Fatal(err)
	}
	assertActivityIDs(t, future, []int64{available.ID})
	foreignFuture, err := repository.GetFutureActivities(t.Context(), reader.UserID, domain.FutureActivitiesQuery{CityID: otherOrganizer.CityID, TimeFrom: base.Add(-time.Hour), Limit: 20})
	if err != nil {
		t.Fatal(err)
	}
	assertActivityIDs(t, foreignFuture, []int64{foreign.ID})

	if err := service.LeaveActivity(t.Context(), first.ID, reader.UserID); err != nil {
		t.Fatal(err)
	}
	history, err := repository.GetMyActivities(t.Context(), reader.UserID, domain.MyActivitiesQuery{Scope: "history", Limit: 20})
	if err != nil {
		t.Fatal(err)
	}
	assertActivityIDs(t, history, []int64{first.ID})
}

func assertActivityIDs(t *testing.T, items []domain.ActivityListItem, expected []int64) {
	t.Helper()
	ids := make([]int64, 0, len(items))
	for _, item := range items {
		ids = append(ids, item.ID)
	}
	if !reflect.DeepEqual(ids, expected) {
		t.Errorf("неверный список встреч: получено=%v ожидалось=%v", ids, expected)
	}
}
