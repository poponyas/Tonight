package profile_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ProfileService) GetProfile(
	ctx context.Context,
	userID uuid.UUID,
) (ProfileResult, error) {
	if userID == uuid.Nil {
		return ProfileResult{}, fmt.Errorf("user ID must not be nil: %w", core_errors.ErrUnauthorized)
	}

	profile, city, err := s.profileRepository.GetProfile(ctx, userID)
	if err != nil {
		return ProfileResult{}, fmt.Errorf("get profile: %w", err)
	}

	return s.buildProfileResult(ctx, profile, city)
}
