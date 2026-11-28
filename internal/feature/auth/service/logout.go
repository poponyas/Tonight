package auth_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *AuthService) Logout(
	ctx context.Context,
	userID uuid.UUID,
	sessionID uuid.UUID,
) error {
	if userID == uuid.Nil || sessionID == uuid.Nil {
		return fmt.Errorf("invalid userID or sessionID: %w", core_errors.ErrInvalidRequest)
	}

	if err := s.authRepository.Logout(ctx, userID, sessionID); err != nil {
		return fmt.Errorf("service logout: %w", err)
	}

	return nil
}
