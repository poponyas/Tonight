package domain

import (
	"time"
)

type ActivityListItem struct {
	ID              int64
	Title           string
	CityID          int64
	CityName        string
	CategoryID      int64
	CategoryName    string
	StartsAt        time.Time
	EndsAt          *time.Time
	Capacity        int
	ConfirmedCount  int64
	AvailablePlaces int64
}

type ActivitiesPage struct {
	Items   []ActivityListItem
	Limit   int
	Offset  int
	HasMore bool
}
