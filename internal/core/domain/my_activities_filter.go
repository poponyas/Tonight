package domain

type MyActivitiesFilter struct {
	Scope  *string
	Limit  *int
	Offset *int
}

type MyActivitiesQuery struct {
	Scope  string
	Limit  int
	Offset int
}
