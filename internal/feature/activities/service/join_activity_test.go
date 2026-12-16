package activities_service_test

import (
	"context"
	"errors"
	"sync"
	"testing"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

type Result struct {
	registration domain.Registration
	errMsg       error
}

func TestJoinActivityConcurrent(t *testing.T) {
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
		Title:        "concurrent_join_test",
		LocationText: "here",
		StartsAt:     time.Now().UTC().Add(5 * time.Hour),
		Capacity:     2,
		InterestIDs:  []int64{organizer.InterestID},
	})
	if err != nil {
		t.Fatalf("создание встречи: %v", err)
	}

	if pool.Pool.Config().MaxConns < 4 {
		t.Fatal("для теста необходимы минимум четыре подключения: блокировка, наблюдение и два вступления")
	}
	blocker, err := pool.Pool.Begin(t.Context())
	if err != nil {
		t.Fatalf("начало блокирующей транзакции: %v", err)
	}
	t.Cleanup(func() {
		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = blocker.Rollback(ctx)
	})
	var lockedID int64
	if err := blocker.QueryRow(t.Context(), `SELECT id FROM activities WHERE id = $1 FOR UPDATE`, activity.ID).Scan(&lockedID); err != nil {
		t.Fatalf("блокировка встречи: %v", err)
	}

	observer, err := pool.Pool.Acquire(t.Context())
	if err != nil {
		t.Fatalf("подключение наблюдателя: %v", err)
	}
	t.Cleanup(observer.Release)

	firstConnection, err := pool.Pool.Acquire(t.Context())
	if err != nil {
		t.Fatalf("первое подключение вступления: %v", err)
	}
	secondConnection, err := pool.Pool.Acquire(t.Context())
	if err != nil {
		firstConnection.Release()
		t.Fatalf("второе подключение вступления: %v", err)
	}
	workerPIDs := []int64{
		int64(firstConnection.Conn().PgConn().PID()),
		int64(secondConnection.Conn().PgConn().PID()),
	}
	firstConnection.Release()
	secondConnection.Release()

	registrationsResult := make(chan Result, 2)
	workerCtx, cancelWorkers := context.WithCancel(t.Context())
	var wg sync.WaitGroup
	t.Cleanup(func() {
		cancelWorkers()
		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = blocker.Rollback(ctx)
		wg.Wait()
	})
	wg.Add(2)
	go func() {
		defer wg.Done()
		result, err := service.JoinActivity(workerCtx, activity.ID, participant.UserID, false)
		regResult := Result{
			registration: result,
			errMsg:       err,
		}

		registrationsResult <- regResult
	}()

	go func() {
		defer wg.Done()
		result, err := service.JoinActivity(workerCtx, activity.ID, waiting.UserID, false)
		regResult := Result{
			registration: result,
			errMsg:       err,
		}

		registrationsResult <- regResult
	}()

	go func() {
		wg.Wait()
		close(registrationsResult)
	}()

	const waitingQuery = `
		SELECT count(*)
		FROM pg_stat_activity
		WHERE datname = current_database()
		  AND pid = ANY($1)
		  AND wait_event_type = 'Lock'
		  AND cardinality(pg_blocking_pids(pid)) > 0
	`
	waitCtx, cancelWait := context.WithTimeout(t.Context(), 5*time.Second)
	defer cancelWait()
	ticker := time.NewTicker(10 * time.Millisecond)
	defer ticker.Stop()
	for {
		var waitingCount int64
		if err := observer.QueryRow(waitCtx, waitingQuery, workerPIDs).Scan(&waitingCount); err != nil {
			t.Fatalf("проверка ожидающих подключений: %v", err)
		}
		if waitingCount == 2 {
			t.Logf("оба независимых подключения ожидают блокировки: PID %v", workerPIDs)
			break
		}
		select {
		case <-waitCtx.Done():
			t.Fatalf("не дождались двух заблокированных вступлений: %v", waitCtx.Err())
		case <-ticker.C:
		}
	}
	if err := blocker.Commit(t.Context()); err != nil {
		t.Fatalf("освобождение блокировки встречи: %v", err)
	}

	var winnerID uuid.UUID
	var successfulCount, waitlistRequiredCount int
	for res := range registrationsResult {
		switch {
		case res.errMsg == nil:
			successfulCount++
			winnerID = res.registration.UserID
			if res.registration.State != domain.RegistrationConfirmed || res.registration.ConfirmedAt == nil {
				t.Errorf("успешное вступление должно вернуть confirmed с временем подтверждения: %+v", res.registration)
			}
		case errors.Is(res.errMsg, core_errors.ErrWaitlistRequired):
			waitlistRequiredCount++
		default:
			t.Errorf("неожиданная ошибка вступления: %v", res.errMsg)
		}
	}
	if successfulCount != 1 || waitlistRequiredCount != 1 {
		t.Errorf("ожидались один confirmed и один ErrWaitlistRequired: успешных=%d отказов=%d",
			successfulCount, waitlistRequiredCount)
	}

	if winnerID != participant.UserID && winnerID != waiting.UserID {
		t.Fatalf("победитель должен быть одним из двух участников: %v", winnerID)
	}
	loserID := participant.UserID
	if winnerID == participant.UserID {
		loserID = waiting.UserID
	}

	const queryCheck = `
		SELECT count(*) FILTER (WHERE r.state = 'confirmed') AS count_confirmed,
		       NOT EXISTS (
		           SELECT 1 FROM registrations AS loser
		           WHERE loser.activity_id = $1 AND loser.user_id = $2
		       ),
		       EXISTS (
		           SELECT 1 FROM registrations AS organizer
		           WHERE organizer.activity_id = $1 AND organizer.user_id = $3
		             AND organizer.state = 'confirmed'
		       ),
		       EXISTS (
		           SELECT 1 FROM registrations AS winner
		           WHERE winner.activity_id = $1 AND winner.user_id = $4
		             AND winner.state = 'confirmed'
		       )
		FROM registrations AS r
		WHERE r.activity_id = $1
	`
	var countConfirmed int64
	var loserHasNoRegistrations, organizerConfirmed, winnerConfirmed bool
	if err := pool.Pool.QueryRow(t.Context(), queryCheck, activity.ID, loserID, organizer.UserID, winnerID).Scan(
		&countConfirmed, &loserHasNoRegistrations, &organizerConfirmed, &winnerConfirmed,
	); err != nil {
		t.Fatalf("проверка регистраций после конкурентного вступления: %v", err)
	}
	if countConfirmed != 2 || !loserHasNoRegistrations || !organizerConfirmed || !winnerConfirmed {
		t.Errorf("неверный итог: confirmed=%d проигравший без регистрации=%t организатор confirmed=%t победитель confirmed=%t",
			countConfirmed, loserHasNoRegistrations, organizerConfirmed, winnerConfirmed)
	}
}
