package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	pb "github.com/poponyas/Tonight/internal/feature/activities/recommendationpb"
)

type recommendationRepository interface {
	GetRecommendationInput(context.Context, uuid.UUID) (domain.RecommendationInput, error)
}

type RecommendationService struct {
	repository recommendationRepository
	ranker     pb.RecommendationServiceClient
}

func NewRecommendationService(repository recommendationRepository, ranker pb.RecommendationServiceClient) *RecommendationService {
	return &RecommendationService{repository: repository, ranker: ranker}
}

func (s *RecommendationService) GetRecommendations(ctx context.Context, userID uuid.UUID, requestedLimit *int) ([]domain.RecommendedActivity, error) {
	limit := 6
	if requestedLimit != nil {
		limit = *requestedLimit
	}
	if limit < 1 || limit > 100 {
		return nil, fmt.Errorf("limit must be between 1 and 100: %w", core_errors.ErrInvalidRequest)
	}

	input, err := s.repository.GetRecommendationInput(ctx, userID)
	if err != nil {
		return nil, err
	}
	if len(input.Candidates) == 0 {
		return []domain.RecommendedActivity{}, nil
	}

	request := &pb.RankRequest{
		CityId:      input.CityID,
		InterestIds: input.InterestIDs,
		Candidates:  make([]*pb.Candidate, 0, len(input.Candidates)),
		Limit:       int32(limit),
	}
	cards := make(map[int64]domain.ActivityListItem, len(input.Candidates))
	for _, candidate := range input.Candidates {
		cards[candidate.ID] = candidate.ActivityListItem
		request.Candidates = append(request.Candidates, &pb.Candidate{
			ActivityId:  candidate.ID,
			CityId:      candidate.CityID,
			InterestIds: candidate.InterestIDs,
		})
	}

	rankCtx, cancel := context.WithTimeout(ctx, 2*time.Second)
	defer cancel()
	ranking, err := s.ranker.Rank(rankCtx, request)
	if err != nil {
		return nil, fmt.Errorf("rank recommendations: %w", err)
	}
	if len(ranking.GetItems()) != min(limit, len(cards)) {
		return nil, fmt.Errorf("rank recommendations: unexpected result count")
	}

	items := make([]domain.RecommendedActivity, 0, len(ranking.GetItems()))
	for _, ranked := range ranking.GetItems() {
		card, ok := cards[ranked.GetActivityId()]
		if !ok {
			return nil, fmt.Errorf("rank recommendations: unexpected activity ID %d", ranked.GetActivityId())
		}
		delete(cards, card.ID)
		items = append(items, domain.RecommendedActivity{
			ActivityListItem:     card,
			MatchedInterestCount: ranked.GetMatchedInterestCount(),
		})
	}
	return items, nil
}
