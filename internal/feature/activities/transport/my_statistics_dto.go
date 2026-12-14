package activities_transport

import "github.com/poponyas/Tonight/internal/core/domain"

type MyStatisticsInput struct {
	Year  int64 `json:"year"`
	Month int64 `json:"month"`
}

type MyStatisticsOutput struct {
	Year             int64 `json:"year"`
	Month            int64 `json:"month"`
	CompletedCount   int64 `json:"completed_count"`
	CancelledCount   int64 `json:"cancelled_count"`
	NotAdmittedCount int64 `json:"not_admitted_count"`
}

func newMyStatisticsOutput(statistics domain.MyActivityStatistics) MyStatisticsOutput {
	return MyStatisticsOutput{
		Year:             statistics.Year,
		Month:            statistics.Month,
		CompletedCount:   statistics.CompletedCount,
		CancelledCount:   statistics.CancelledCount,
		NotAdmittedCount: statistics.NotAdmittedCount,
	}
}
