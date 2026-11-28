package auth_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *AuthService) Authenticate(ctx context.Context, accessToken string) (domain.AuthSession, error) {
	claims, err := s.accessTokenManager.ParseAccessToken(accessToken)
	if err != nil {
		return domain.AuthSession{}, core_errors.ErrUnauthorized
	}
	userID, err := uuid.Parse(claims.Subject)
	if err != nil {
		return domain.AuthSession{}, core_errors.ErrUnauthorized
	}
	active, err := s.authRepository.IsSessionActive(ctx, userID, claims.SessionID)
	if err != nil {
		return domain.AuthSession{}, fmt.Errorf("check auth session: %w", err)
	}
	if !active {
		return domain.AuthSession{}, core_errors.ErrUnauthorized
	}
	return domain.AuthSession{UserID: userID, SessionID: claims.SessionID}, nil
}
