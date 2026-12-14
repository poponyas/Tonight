package domain

import "time"

type WaitlistStatisticsFilter struct {
	DateFrom time.Time
	DateTo   time.Time
	CityID   *int64
}

type WaitlistWeekStatistics struct {
	WeekStart                        time.Time
	WaitlistedCount                  int64
	PromotedCount                    int64
	CancelledBeforeConfirmationCount int64
	StillWaitingCount                int64
	ConversionPercent                *float64
	AvgWaitSeconds                   *float64
	ConversionChangePP               *float64
}
