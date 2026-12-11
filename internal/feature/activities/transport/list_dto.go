package activities_transport

import (
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type ActivityListItemOutput struct {
	ID              int64      `json:"id"`
	Title           string     `json:"title"`
	CityID          int64      `json:"city_id"`
	CityName        string     `json:"city_name"`
	CategoryID      int64      `json:"category_id"`
	CategoryName    string     `json:"category_name"`
	StartsAt        time.Time  `json:"starts_at"`
	EndsAt          *time.Time `json:"ends_at"`
	Capacity        int        `json:"capacity"`
	ConfirmedCount  int64      `json:"confirmed_count"`
	AvailablePlaces int64      `json:"available_places"`
}

type ActivitiesPageOutput struct {
	Items   []ActivityListItemOutput `json:"items"`
	Limit   int                      `json:"limit"`
	Offset  int                      `json:"offset"`
	HasMore bool                     `json:"has_more"`
}

func newActivitiesPageOutput(page domain.ActivitiesPage) ActivitiesPageOutput {
	items := make([]ActivityListItemOutput, len(page.Items))
	for i, item := range page.Items {
		items[i] = newActivityListItemOutput(item)
	}
	return ActivitiesPageOutput{
		Items:   items,
		Limit:   page.Limit,
		Offset:  page.Offset,
		HasMore: page.HasMore,
	}
}

func newActivityListItemOutput(item domain.ActivityListItem) ActivityListItemOutput {
	return ActivityListItemOutput{
		ID:              item.ID,
		Title:           item.Title,
		CityID:          item.CityID,
		CityName:        item.CityName,
		CategoryID:      item.CategoryID,
		CategoryName:    item.CategoryName,
		StartsAt:        item.StartsAt,
		EndsAt:          item.EndsAt,
		Capacity:        item.Capacity,
		ConfirmedCount:  item.ConfirmedCount,
		AvailablePlaces: item.AvailablePlaces,
	}
}
