package activity_chat_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivityChatService) GetChatAccess(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
) (bool, error) {
	if activityID <= 0 {
		return false, fmt.Errorf("activity ID must be positive: %w", core_errors.ErrInvalidRequest)
	}

	if userID == uuid.Nil {
		return false, fmt.Errorf("user ID must not be empty: %w", core_errors.ErrUnauthorized)
	}

	access, err := s.activityChatRepository.GetChatAccess(
		ctx,
		activityID,
		userID,
	)

	if err != nil {
		return false, fmt.Errorf("get chat access: %w", err)
	}
	if !access {
		return false, core_errors.ErrChatForbidden
	}

	return access, nil
}
