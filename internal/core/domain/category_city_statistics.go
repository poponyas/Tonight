package domain

import "time"

type CategoryCityStatisticsFilter struct {
	DateFrom      time.Time
	DateTo        time.Time
	CityID        *int64
	MinActivities *int64
}

type CategoryCityStatistics struct {
	CityID           int64
	CityName         string
	CategoryID       int64
	CategoryName     string
	ActivitiesCount  int64
	TotalCapacity    int64
	ConfirmedCount   int64
	WaitlistedCount  int64
	OccupancyPercent float64
	Rank             int64
}
