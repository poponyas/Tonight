package domain

import "time"

type FutureActivitiesFilter struct {
	CityID   int64
	TimeFrom time.Time
	TimeTo   *time.Time
	Limit    *int
	Offset   *int
}

type FutureActivitiesQuery struct {
	CityID   int64
	TimeFrom time.Time
	TimeTo   *time.Time
	Limit    int
	Offset   int
}
