package activities_transport

import (
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type AppStatisticsInput struct {
	DateFrom time.Time `json:"date_from"`
	DateTo   time.Time `json:"date_to"`
}

func (input AppStatisticsInput) toDomain() domain.AppStatisticsFilter {
	return domain.AppStatisticsFilter{DateFrom: input.DateFrom, DateTo: input.DateTo}
}

type AppStatisticsOutput struct {
	NewUsersCount          int64 `json:"new_users_count"`
	DeletedUsersCount      int64 `json:"deleted_users_count"`
	CreatedActivitiesCount int64 `json:"created_activities_count"`
	CompletedCount         int64 `json:"completed_count"`
	CancelledCount         int64 `json:"cancelled_count"`
	PlannedCount           int64 `json:"planned_count"`
	OngoingCount           int64 `json:"ongoing_count"`
}

func newAppStatisticsOutput(statistics domain.AppStatistics) AppStatisticsOutput {
	return AppStatisticsOutput{
		NewUsersCount:          statistics.NewUsersCount,
		DeletedUsersCount:      statistics.DeletedUsersCount,
		CreatedActivitiesCount: statistics.CreatedActivitiesCount,
		CompletedCount:         statistics.CompletedCount,
		CancelledCount:         statistics.CancelledCount,
		PlannedCount:           statistics.PlannedCount,
		OngoingCount:           statistics.OngoingCount,
	}
}
