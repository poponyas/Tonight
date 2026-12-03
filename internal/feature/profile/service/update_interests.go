package profile_service

import (
	"context"
	"fmt"
	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ProfileService) UpdateInterests(
	ctx context.Context,
	userID uuid.UUID,
	interestIDs []int64,
) ([]domain.Interest, error) {
	if userID == uuid.Nil {
		return nil, fmt.Errorf("user ID must not be nil: %w", core_errors.ErrUnauthorized)
	}
	if interestIDs == nil {
		return nil, fmt.Errorf("interest_ids must be an array: %w", core_errors.ErrInvalidRequest)
	}
	seen := make(map[int64]struct{}, len(interestIDs))
	for _, id := range interestIDs {
		if id <= 0 {
			return nil, fmt.Errorf("interest ID must be positive: %w", core_errors.ErrInvalidRequest)
		}
		if _, duplicate := seen[id]; duplicate {
			return nil, fmt.Errorf("interest IDs must be unique: %w", core_errors.ErrInvalidRequest)
		}
		seen[id] = struct{}{}
	}
	interests, err := s.profileRepository.UpdateInterests(ctx, userID, interestIDs)
	if err != nil {
		return nil, fmt.Errorf("update interests: %w", err)
	}
	return interests, nil
}
