package activities_transport

import (
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type WaitlistStatisticsInput struct {
	DateFrom time.Time `json:"date_from"`
	DateTo   time.Time `json:"date_to"`
	CityID   *int64    `json:"city_id,omitempty"`
}

func (input WaitlistStatisticsInput) toDomain() domain.WaitlistStatisticsFilter {
	return domain.WaitlistStatisticsFilter{DateFrom: input.DateFrom, DateTo: input.DateTo, CityID: input.CityID}
}

type WaitlistWeekStatisticsOutput struct {
	WeekStart                        string   `json:"week_start"`
	WaitlistedCount                  int64    `json:"waitlisted_count"`
	PromotedCount                    int64    `json:"promoted_count"`
	CancelledBeforeConfirmationCount int64    `json:"cancelled_before_confirmation_count"`
	StillWaitingCount                int64    `json:"still_waiting_count"`
	ConversionPercent                *float64 `json:"conversion_percent"`
	AvgWaitSeconds                   *float64 `json:"avg_wait_seconds"`
	ConversionChangePP               *float64 `json:"conversion_change_pp"`
}

type WaitlistStatisticsResponse struct {
	Items []WaitlistWeekStatisticsOutput `json:"items"`
}

func newWaitlistStatisticsResponse(statistics []domain.WaitlistWeekStatistics) WaitlistStatisticsResponse {
	items := make([]WaitlistWeekStatisticsOutput, 0, len(statistics))
	for _, item := range statistics {
		items = append(items, WaitlistWeekStatisticsOutput{
			WeekStart:                        item.WeekStart.UTC().Format(time.DateOnly),
			WaitlistedCount:                  item.WaitlistedCount,
			PromotedCount:                    item.PromotedCount,
			CancelledBeforeConfirmationCount: item.CancelledBeforeConfirmationCount,
			StillWaitingCount:                item.StillWaitingCount,
			ConversionPercent:                item.ConversionPercent,
			AvgWaitSeconds:                   item.AvgWaitSeconds,
			ConversionChangePP:               item.ConversionChangePP,
		})
	}
	return WaitlistStatisticsResponse{Items: items}
}
