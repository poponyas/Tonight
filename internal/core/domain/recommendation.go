package domain

type RecommendationCandidate struct {
	ActivityListItem
	InterestIDs []int64
}

type RecommendationInput struct {
	CityID      int64
	InterestIDs []int64
	Candidates  []RecommendationCandidate
}

type RecommendedActivity struct {
	ActivityListItem
	MatchedInterestCount int32
}
