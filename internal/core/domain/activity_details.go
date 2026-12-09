package domain

type ActivityDetails struct {
	Activity
	CityName               string
	CategoryName           string
	Interests              []Interest
	ConfirmedCount         int64
	AvailablePlaces        int64
	ActivityAvailableState *string
}
