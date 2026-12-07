package domain

import "time"

type ActivitiesFilter struct {
	CityID     *int64
	CategoryID *int64
	InterestID *int64
	Search     *string
	Sort       *string
	StartsFrom *time.Time
	StartsTo   *time.Time
	Limit      *int
	Offset     *int
}

type ActivitiesQuery struct {
	CityID     *int64
	CategoryID *int64
	InterestID *int64
	Search     string
	Sort       string
	StartsFrom *time.Time
	StartsTo   *time.Time
	Limit      int
	Offset     int
}
