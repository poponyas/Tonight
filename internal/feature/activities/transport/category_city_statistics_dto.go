package activities_transport

import (
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type CategoryCityStatisticsInput struct {
	DateFrom      time.Time `json:"date_from"`
	DateTo        time.Time `json:"date_to"`
	CityID        *int64    `json:"city_id,omitempty"`
	MinActivities *int64    `json:"min_activities,omitempty"`
}

func (input CategoryCityStatisticsInput) toDomain() domain.CategoryCityStatisticsFilter {
	return domain.CategoryCityStatisticsFilter{
		DateFrom:      input.DateFrom,
		DateTo:        input.DateTo,
		CityID:        input.CityID,
		MinActivities: input.MinActivities,
	}
}

type CategoryCityStatisticsOutput struct {
	CityID           int64   `json:"city_id"`
	CityName         string  `json:"city_name"`
	CategoryID       int64   `json:"category_id"`
	CategoryName     string  `json:"category_name"`
	ActivitiesCount  int64   `json:"activities_count"`
	TotalCapacity    int64   `json:"total_capacity"`
	ConfirmedCount   int64   `json:"confirmed_count"`
	WaitlistedCount  int64   `json:"waitlisted_count"`
	OccupancyPercent float64 `json:"occupancy_percent"`
	Rank             int64   `json:"rank"`
}

type CategoryCityStatisticsResponse struct {
	Items []CategoryCityStatisticsOutput `json:"items"`
}

func newCategoryCityStatisticsResponse(statistics []domain.CategoryCityStatistics) CategoryCityStatisticsResponse {
	items := make([]CategoryCityStatisticsOutput, 0, len(statistics))
	for _, item := range statistics {
		items = append(items, CategoryCityStatisticsOutput{
			CityID:           item.CityID,
			CityName:         item.CityName,
			CategoryID:       item.CategoryID,
			CategoryName:     item.CategoryName,
			ActivitiesCount:  item.ActivitiesCount,
			TotalCapacity:    item.TotalCapacity,
			ConfirmedCount:   item.ConfirmedCount,
			WaitlistedCount:  item.WaitlistedCount,
			OccupancyPercent: item.OccupancyPercent,
			Rank:             item.Rank,
		})
	}
	return CategoryCityStatisticsResponse{Items: items}
}
