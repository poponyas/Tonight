package activities_service_test

import (
	"math"
	"reflect"
	"testing"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
)

func insertReportActivity(t *testing.T, pool *core_postgres_pool.Pool, organizer activityFixtures, createdAt, startsAt time.Time, endsAt, cancelledAt *time.Time) int64 {
	t.Helper()
	var reason *string
	if cancelledAt != nil {
		value := "organizer_cancelled"
		reason = &value
	}
	const query = `
		INSERT INTO activities (organizer_id, category_id, city_id, title, location_text,
		    starts_at, ends_at, capacity, created_at, updated_at, cancelled_at, cancellation_reason)
		VALUES ($1, $2, $3, 'Контрольная встреча', 'Контрольное место', $4, $5, 10, $6, $6, $7, $8)
		RETURNING id
	`
	var id int64
	if err := pool.Pool.QueryRow(t.Context(), query, organizer.UserID, organizer.CategoryID, organizer.CityID,
		startsAt, endsAt, createdAt, cancelledAt, reason,
	).Scan(&id); err != nil {
		t.Fatalf("создание контрольной встречи: %v", err)
	}
	state := "confirmed"
	var cancellationReason *string
	if cancelledAt != nil {
		state = "cancelled"
		value := "activity_cancelled"
		cancellationReason = &value
	}
	insertReportRegistration(t, pool, id, organizer.UserID, state, createdAt, nil, &createdAt, cancelledAt, cancellationReason)
	return id
}

func insertReportRegistration(t *testing.T, pool *core_postgres_pool.Pool, activityID int64, userID uuid.UUID,
	state string, createdAt time.Time, waitlistedAt, confirmedAt, cancelledAt *time.Time, reason *string,
) {
	t.Helper()
	const query = `
		INSERT INTO registrations (activity_id, user_id, state, created_at, waitlisted_at,
		    confirmed_at, cancelled_at, cancellation_reason)
		VALUES ($1, $2, $3, $4, $5, $6, $7, $8)
	`
	if _, err := pool.Pool.Exec(t.Context(), query, activityID, userID, state, createdAt,
		waitlistedAt, confirmedAt, cancelledAt, reason,
	); err != nil {
		t.Fatalf("создание контрольного эпизода: %v", err)
	}
}

func TestMyStatisticsControlData(t *testing.T) {
	pool, _ := newActivityEdgeEnvironment(t)
	repository := activities_repository.NewActivitiesRepository(pool)
	organizer := createActivityFixtures(t, pool)
	user := createActivityFixtures(t, pool)
	base := time.Date(2020, time.June, 1, 8, 0, 0, 0, time.UTC)
	created := base.AddDate(0, -1, 0)
	confirmedAt := base.Add(time.Hour)
	waitlistedAt := base.Add(2 * time.Hour)
	cancelledAt := base.Add(4 * time.Hour)
	userLeft, activityCancelled := "user_left", "activity_cancelled"

	completed := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 10), nil, nil)
	insertReportRegistration(t, pool, completed, user.UserID, "confirmed", base, nil, &confirmedAt, nil, nil)

	rejoined := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 11), nil, nil)
	insertReportRegistration(t, pool, rejoined, user.UserID, "cancelled", base, nil, &confirmedAt, &cancelledAt, &userLeft)
	rejoinedAt := cancelledAt.Add(time.Hour)
	insertReportRegistration(t, pool, rejoined, user.UserID, "confirmed", rejoinedAt, nil, &rejoinedAt, nil, nil)

	left := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 12), nil, nil)
	insertReportRegistration(t, pool, left, user.UserID, "cancelled", base, nil, &confirmedAt, &cancelledAt, &userLeft)

	cancelled := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 13), nil, &cancelledAt)
	insertReportRegistration(t, pool, cancelled, user.UserID, "cancelled", base, &waitlistedAt, nil, &cancelledAt, &activityCancelled)

	stillWaiting := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 14), nil, nil)
	insertReportRegistration(t, pool, stillWaiting, user.UserID, "waitlisted", base, &waitlistedAt, nil, nil, nil)
	leftWaitlist := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 15), nil, nil)
	insertReportRegistration(t, pool, leftWaitlist, user.UserID, "cancelled", base, &waitlistedAt, nil, &cancelledAt, &userLeft)

	latestWaitlist := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 16), nil, nil)
	insertReportRegistration(t, pool, latestWaitlist, user.UserID, "cancelled", base, nil, &confirmedAt, &cancelledAt, &userLeft)
	lastWait := cancelledAt.Add(time.Hour)
	lastCancel := lastWait.Add(time.Hour)
	insertReportRegistration(t, pool, latestWaitlist, user.UserID, "cancelled", lastWait, &lastWait, nil, &lastCancel, &userLeft)

	outside := insertReportActivity(t, pool, organizer, created, base.AddDate(0, 1, 0), nil, nil)
	insertReportRegistration(t, pool, outside, user.UserID, "confirmed", base, nil, &confirmedAt, nil, nil)
	insertReportActivity(t, pool, organizer, created, base.AddDate(0, 0, 17), nil, nil)

	got, err := repository.MyStatistics(t.Context(), user.UserID, 2020, 6)
	if err != nil {
		t.Fatalf("личная статистика: %v", err)
	}
	want := domain.MyActivityStatistics{Year: 2020, Month: 6, CompletedCount: 2, CancelledCount: 2, NotAdmittedCount: 3}
	if got != want {
		t.Errorf("неверная личная статистика: получено=%+v ожидалось=%+v", got, want)
	}
	empty, err := repository.MyStatistics(t.Context(), uuid.New(), 2020, 6)
	if err != nil || empty != (domain.MyActivityStatistics{Year: 2020, Month: 6}) {
		t.Errorf("для пользователя без участий ожидались нули: %+v, ошибка=%v", empty, err)
	}
}

func TestAppStatisticsControlData(t *testing.T) {
	pool, _ := newActivityEdgeEnvironment(t)
	repository := activities_repository.NewActivitiesRepository(pool)
	organizer := createActivityFixtures(t, pool)
	base := time.Now().UTC().Truncate(time.Second)
	dateFrom, dateTo := base.Add(-24*time.Hour), base.Add(24*time.Hour)
	if _, err := pool.Pool.Exec(t.Context(), `UPDATE users SET created_at = $1 WHERE id = $2`, dateFrom.Add(-time.Hour), organizer.UserID); err != nil {
		t.Fatal(err)
	}
	for _, tc := range []struct {
		created time.Time
		deleted *time.Time
	}{
		{created: dateFrom},
		{created: base},
		{created: base, deleted: &base},
		{created: dateFrom.Add(-time.Hour), deleted: &dateFrom},
		{created: dateTo, deleted: &dateTo},
	} {
		var email, password *string
		if tc.deleted == nil {
			e, p := uuid.NewString()+"@example.invalid", "control-password-hash"
			email, password = &e, &p
		}
		if _, err := pool.Pool.Exec(t.Context(), `INSERT INTO users (email, password_hash, created_at, deleted_at) VALUES ($1, $2, $3, $4)`,
			email, password, tc.created, tc.deleted,
		); err != nil {
			t.Fatalf("контрольный пользователь: %v", err)
		}
	}
	pastEnd := base.Add(-2 * time.Hour)
	insertReportActivity(t, pool, organizer, dateFrom, base.Add(-4*time.Hour), &pastEnd, nil)
	insertReportActivity(t, pool, organizer, dateFrom.Add(time.Hour), base.Add(5*time.Hour), nil, &base)
	insertReportActivity(t, pool, organizer, base, base.Add(5*time.Hour), nil, nil)
	ongoingEnd := base.Add(time.Hour)
	insertReportActivity(t, pool, organizer, dateFrom, base.Add(-time.Hour), &ongoingEnd, nil)
	insertReportActivity(t, pool, organizer, dateTo, dateTo.Add(5*time.Hour), nil, nil)
	insertReportActivity(t, pool, organizer, dateFrom.Add(-time.Hour), base.Add(5*time.Hour), nil, nil)

	got, err := repository.AppStatistics(t.Context(), dateFrom, dateTo)
	if err != nil {
		t.Fatalf("статистика приложения: %v", err)
	}
	want := domain.AppStatistics{NewUsersCount: 3, DeletedUsersCount: 2, CreatedActivitiesCount: 4,
		CompletedCount: 1, CancelledCount: 1, PlannedCount: 1, OngoingCount: 1}
	if got != want {
		t.Errorf("неверная статистика приложения: получено=%+v ожидалось=%+v", got, want)
	}
	empty, err := repository.AppStatistics(t.Context(), base.AddDate(-20, 0, 0), base.AddDate(-19, 0, 0))
	if err != nil || empty != (domain.AppStatistics{}) {
		t.Errorf("для пустого периода ожидались нули: %+v, ошибка=%v", empty, err)
	}
}

func TestWaitlistStatisticsControlData(t *testing.T) {
	pool, _ := newActivityEdgeEnvironment(t)
	repository := activities_repository.NewActivitiesRepository(pool)
	organizer := createActivityFixtures(t, pool)
	otherCity := createActivityFixtures(t, pool)
	base := time.Date(2020, time.June, 1, 0, 0, 0, 0, time.UTC)
	dateTo := base.AddDate(0, 0, 21)
	activity := insertReportActivity(t, pool, organizer, base.Add(-24*time.Hour), base.AddDate(0, 1, 0), nil, nil)
	otherActivity := insertReportActivity(t, pool, otherCity, base.Add(-24*time.Hour), base.AddDate(0, 1, 0), nil, nil)
	addEpisode := func(activityID int64, waited time.Time, state string, delay time.Duration) {
		t.Helper()
		user := createActivityFixtures(t, pool)
		var confirmedAt, cancelledAt *time.Time
		var reason *string
		if state == "confirmed" {
			confirmed := waited.Add(delay)
			confirmedAt = &confirmed
		}
		if state == "cancelled" {
			cancelled, value := waited.Add(time.Hour), "user_left"
			cancelledAt, reason = &cancelled, &value
		}
		insertReportRegistration(t, pool, activityID, user.UserID, state, waited, &waited, confirmedAt, cancelledAt, reason)
	}
	addEpisode(activity, base, "confirmed", 60*time.Second)
	addEpisode(activity, base.Add(time.Hour), "confirmed", 180*time.Second)
	addEpisode(activity, base.Add(2*time.Hour), "cancelled", 0)
	addEpisode(activity, base.Add(3*time.Hour), "waitlisted", 0)
	addEpisode(activity, base.AddDate(0, 0, 7), "confirmed", 300*time.Second)
	addEpisode(activity, dateTo, "waitlisted", 0)
	addEpisode(activity, base.Add(-time.Hour), "waitlisted", 0)
	addEpisode(otherActivity, base.Add(4*time.Hour), "confirmed", 600*time.Second)

	got, err := repository.WaitlistStatistics(t.Context(), base, dateTo, &organizer.CityID)
	if err != nil {
		t.Fatalf("статистика очереди: %v", err)
	}
	floatPtr := func(v float64) *float64 { return &v }
	want := []domain.WaitlistWeekStatistics{
		{WeekStart: base, WaitlistedCount: 4, PromotedCount: 2, CancelledBeforeConfirmationCount: 1, StillWaitingCount: 1,
			ConversionPercent: floatPtr(50), AvgWaitSeconds: floatPtr(120)},
		{WeekStart: base.AddDate(0, 0, 7), WaitlistedCount: 1, PromotedCount: 1,
			ConversionPercent: floatPtr(100), AvgWaitSeconds: floatPtr(300), ConversionChangePP: floatPtr(50)},
		{WeekStart: base.AddDate(0, 0, 14)},
	}
	if !reflect.DeepEqual(got, want) {
		t.Errorf("неверная понедельная статистика:\nполучено=%+v\nожидалось=%+v", got, want)
	}
	allCities, err := repository.WaitlistStatistics(t.Context(), base, dateTo, nil)
	if err != nil {
		t.Fatal(err)
	}
	if len(allCities) != 3 || allCities[0].WaitlistedCount != 5 || allCities[0].PromotedCount != 3 ||
		allCities[0].ConversionPercent == nil || math.Abs(*allCities[0].ConversionPercent-60) > 0.001 ||
		allCities[0].AvgWaitSeconds == nil || math.Abs(*allCities[0].AvgWaitSeconds-280) > 0.001 ||
		allCities[1].ConversionChangePP == nil || math.Abs(*allCities[1].ConversionChangePP-40) > 0.001 {
		t.Errorf("неверная статистика без фильтра города: %+v", allCities)
	}
	missingCity := int64(-1)
	empty, err := repository.WaitlistStatistics(t.Context(), base, dateTo, &missingCity)
	if err != nil || len(empty) != 3 {
		t.Fatalf("пустой город должен вернуть три календарные недели: %v, %v", empty, err)
	}
	for _, week := range empty {
		if week.WaitlistedCount != 0 || week.PromotedCount != 0 || week.ConversionPercent != nil || week.AvgWaitSeconds != nil || week.ConversionChangePP != nil {
			t.Errorf("в пустой неделе ожидались нули и NULL для производных показателей: %+v", week)
		}
	}
}
