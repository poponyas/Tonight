package auth_service

import (
	"context"
	"errors"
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
	session, err := s.authRepository.GetActiveSession(ctx, userID, claims.SessionID)
	if errors.Is(err, core_errors.ErrUnauthorized) {
		return domain.AuthSession{}, core_errors.ErrUnauthorized
	}
	if err != nil {
		return domain.AuthSession{}, fmt.Errorf("check auth session: %w", err)
	}
	return session, nil
}
