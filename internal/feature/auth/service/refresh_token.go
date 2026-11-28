package auth_service

import (
	"context"
	"fmt"
	"strings"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_token "github.com/poponyas/Tonight/internal/core/security/token"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
)

func (s *AuthService) RefreshToken(ctx context.Context, refreshToken string) (RefreshTokenResult, error) {
	if strings.TrimSpace(refreshToken) == "" {
		return RefreshTokenResult{}, core_errors.ErrInvalidRequest
	}

	tokenHash := core_token.HashRefreshToken(refreshToken)
	var result RefreshTokenResult
	err := s.authRepository.RotateRefreshToken(ctx, tokenHash, func(session auth_repository.AuthSessionModel) (string, error) {
		accessToken, accessTokenExpiresAt, err := s.accessTokenManager.GenerateAccessToken(session.UserID, session.SessionID)
		if err != nil {
			return "", fmt.Errorf("generate access token: %w", err)
		}
		newRefreshToken, err := core_token.GenerateRefreshToken()
		if err != nil {
			return "", fmt.Errorf("generate refresh token: %w", err)
		}

		result = RefreshTokenResult{
			UserID:                session.UserID,
			AccessToken:           accessToken,
			AccessTokenExpiresAt:  accessTokenExpiresAt,
			RefreshToken:          newRefreshToken,
			RefreshTokenExpiresAt: session.ExpiresAt,
		}
		return core_token.HashRefreshToken(newRefreshToken), nil
	})
	if err != nil {
		return RefreshTokenResult{}, fmt.Errorf("rotate refresh token: %w", err)
	}
	return result, nil
}
