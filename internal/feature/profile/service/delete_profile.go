package profile_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ProfileService) DeleteProfile(
	ctx context.Context,
	userID uuid.UUID,
) error {
	if userID == uuid.Nil {
		return fmt.Errorf("user ID must not be nil: %w", core_errors.ErrUnauthorized)
	}

	objectKey, err := s.profileRepository.DeleteProfile(ctx, userID, func(data domain.LeaveActivityData) (bool, error) {
		if data.CurrentRegistration == nil || data.CurrentRegistration.State != domain.RegistrationConfirmed {
			return false, nil
		}
		return data.CanPromoteWaitlistHead(time.Now()), nil
	})

	if err != nil {
		return fmt.Errorf("delete profile: %w", err)
	}
	if objectKey != nil {
		s.cleanupAvatar(ctx, *objectKey)
	}

	return nil
}
