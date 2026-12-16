package activities_service_test

import (
	"context"
	"errors"
	"sync"
	"testing"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

func TestTransactionDeadlock(t *testing.T) {
	pool := newTestPool(t)
	if pool.Pool.Config().MaxConns < 2 {
		t.Fatal("для deadlock нужны два независимых подключения")
	}

	if err := resetTestData(t, pool); err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() {
		if err := resetTestData(t, pool); err != nil {
			t.Errorf("cleanup test data: %v", err)
		}
	})
	organizer := createActivityFixtures(t, pool)
	repository := activities_repository.NewActivitiesRepository(pool)
	service := activities_service.NewActivitiesService(repository, avatarURL{})
	input := domain.Activity{
		OrganizerID:  organizer.UserID,
		CategoryID:   organizer.CategoryID,
		CityID:       organizer.CityID,
		Title:        "deadlock_activity_a",
		LocationText: "here",
		StartsAt:     time.Now().UTC().Add(5 * time.Hour),
		Capacity:     2,
		InterestIDs:  []int64{organizer.InterestID},
	}
	firstActivity, err := service.CreateActivity(t.Context(), input)
	if err != nil {
		t.Fatalf("создание первой встречи: %v", err)
	}
	input.Title = "deadlock_activity_b"
	input.StartsAt = input.StartsAt.Add(4 * time.Hour)
	secondActivity, err := service.CreateActivity(t.Context(), input)
	if err != nil {
		t.Fatalf("создание второй встречи: %v", err)
	}
	var auditCountBefore int64
	if err := pool.Pool.QueryRow(t.Context(), `SELECT count(*) FROM audit_log`).Scan(&auditCountBefore); err != nil {
		t.Fatalf("подсчёт аудита перед конфликтом: %v", err)
	}

	ctx, cancel := context.WithTimeout(t.Context(), 15*time.Second)
	start := make(chan struct{})
	ready := make(chan error, 2)
	type transactionResult struct {
		id  int
		pid uint32
		err error
	}
	results := make(chan transactionResult, 2)
	var workers sync.WaitGroup
	t.Cleanup(func() {
		cancel()
		workers.Wait()
	})

	runTransaction := func(id int, firstRow, secondRow int64, suffix string) transactionResult {
		result := transactionResult{id: id}
		tx, err := pool.Pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
		if err != nil {
			ready <- err
			result.err = err
			return result
		}
		defer func() {
			rollbackCtx, rollbackCancel := context.WithTimeout(context.Background(), 5*time.Second)
			defer rollbackCancel()
			_ = tx.Rollback(rollbackCtx)
		}()
		result.pid = tx.Conn().PgConn().PID()

		if err := core_postgres_pool.SetAuditActor(ctx, tx, organizer.UserID); err != nil {
			ready <- err
			result.err = err
			return result
		}
		const query = `UPDATE activities SET title = title || $1, updated_at = clock_timestamp() WHERE id = $2`
		_, err = tx.Exec(ctx, query, suffix, firstRow)
		ready <- err
		if err != nil {
			result.err = err
			return result
		}
		select {
		case <-start:
		case <-ctx.Done():
			result.err = ctx.Err()
			return result
		}

		if _, err := tx.Exec(ctx, query, suffix, secondRow); err != nil {
			result.err = err
			return result
		}
		result.err = tx.Commit(ctx)
		return result
	}

	workers.Add(2)
	go func() {
		defer workers.Done()
		results <- runTransaction(1, firstActivity.ID, secondActivity.ID, "_tx1")
	}()
	go func() {
		defer workers.Done()
		results <- runTransaction(2, secondActivity.ID, firstActivity.ID, "_tx2")
	}()

	for range 2 {
		select {
		case err := <-ready:
			if err != nil {
				t.Fatalf("первое изменение строки: %v", err)
			}
		case <-ctx.Done():
			t.Fatalf("ожидание первых блокировок: %v", ctx.Err())
		}
	}
	close(start)

	var committedCount, deadlockCount, winnerID int
	pids := make(map[uint32]struct{}, 2)
	for range 2 {
		var result transactionResult
		select {
		case result = <-results:
		case <-ctx.Done():
			t.Fatalf("ожидание завершения транзакций: %v", ctx.Err())
		}
		pids[result.pid] = struct{}{}
		if result.err == nil {
			committedCount++
			winnerID = result.id
			t.Logf("транзакция %d, PID %d: COMMIT", result.id, result.pid)
			continue
		}
		var pgErr *pgconn.PgError
		if !errors.As(result.err, &pgErr) || pgErr.Code != "40P01" {
			t.Fatalf("ожидалась ошибка deadlock 40P01, получено: %v", result.err)
		}
		deadlockCount++
		t.Logf("транзакция %d, PID %d: SQLSTATE %s, ROLLBACK", result.id, result.pid, pgErr.Code)
	}
	workers.Wait()
	if len(pids) != 2 || committedCount != 1 || deadlockCount != 1 {
		t.Fatalf("ожидались два подключения, один COMMIT и один deadlock: подключений=%d COMMIT=%d deadlock=%d",
			len(pids), committedCount, deadlockCount)
	}

	var firstTitle, secondTitle string
	const titlesQuery = `
		SELECT (SELECT title FROM activities WHERE id = $1),
		       (SELECT title FROM activities WHERE id = $2)
	`
	if err := pool.Pool.QueryRow(t.Context(), titlesQuery, firstActivity.ID, secondActivity.ID).Scan(&firstTitle, &secondTitle); err != nil {
		t.Fatalf("проверка встреч после конфликта: %v", err)
	}
	suffix := "_tx1"
	if winnerID == 2 {
		suffix = "_tx2"
	}
	if firstTitle != firstActivity.Title+suffix || secondTitle != secondActivity.Title+suffix {
		t.Errorf("изменения проигравшей транзакции не откатились: названия=(%q, %q), ожидались=(%q, %q)",
			firstTitle, secondTitle, firstActivity.Title+suffix, secondActivity.Title+suffix)
	}

	const auditQuery = `
		SELECT count(*), count(*) FILTER (
		    WHERE entity_type = 'activities' AND entity_id IN ($1, $2)
		      AND operation = 'UPDATE' AND actor_id = $3
		      AND occurred_at IS NOT NULL
		      AND old_data->>'title' = CASE
		          WHEN entity_id = $1 THEN $4 ELSE $5
		      END
		      AND new_data = (
		          SELECT to_jsonb(a) FROM activities AS a WHERE a.id = audit_log.entity_id
		      )
		)
		FROM audit_log
	`
	var auditCountAfter, validUpdates int64
	if err := pool.Pool.QueryRow(t.Context(), auditQuery,
		firstActivity.ID, secondActivity.ID, organizer.UserID, firstActivity.Title, secondActivity.Title,
	).Scan(&auditCountAfter, &validUpdates); err != nil {
		t.Fatalf("проверка аудита после конфликта: %v", err)
	}
	if auditCountAfter-auditCountBefore != 2 || validUpdates != 2 {
		t.Errorf("аудит должен содержать только два изменения победителя: новых=%d корректных=%d",
			auditCountAfter-auditCountBefore, validUpdates)
	}
}
