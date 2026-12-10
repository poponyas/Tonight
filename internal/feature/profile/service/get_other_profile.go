package profile_service

import (
	"context"
	"errors"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ProfileService) GetOtherProfile(
	ctx context.Context,
	userID uuid.UUID,
) (ProfileResult, error) {
	if userID == uuid.Nil {
		return ProfileResult{}, fmt.Errorf("user ID must not be nil: %w", core_errors.ErrInvalidRequest)
	}

	otherProfile, city, err := s.profileRepository.GetOtherProfile(ctx, userID)
	if errors.Is(err, core_errors.ErrNoRows) {
		return ProfileResult{}, core_errors.ErrProfileNotFound
	}
	if err != nil {
		return ProfileResult{}, fmt.Errorf("get other profile: %w", err)
	}

	return s.buildProfileResult(ctx, otherProfile, city)
}
