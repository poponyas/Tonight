package profile_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ProfileService) DeleteAvatar(
	ctx context.Context,
	userID uuid.UUID,
) error {
	if userID == uuid.Nil {
		return fmt.Errorf("user_id must be not nil value: %w", core_errors.ErrUnauthorized)
	}

	oldObjectKey, err := s.profileRepository.UpdateAvatar(
		ctx,
		userID,
		nil,
	)

	if err != nil {
		return fmt.Errorf("update avatar url: %w", err)
	}

	if oldObjectKey == nil {
		return nil
	} else {
		s.cleanupAvatar(ctx, *oldObjectKey)
	}

	return nil
}
