package domain

import "time"

type AppStatisticsFilter struct {
	DateFrom time.Time
	DateTo   time.Time
}

type AppStatistics struct {
	NewUsersCount          int64
	DeletedUsersCount      int64
	CreatedActivitiesCount int64
	CompletedCount         int64
	CancelledCount         int64
	PlannedCount           int64
	OngoingCount           int64
}
