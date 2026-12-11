package auth_service

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_token "github.com/poponyas/Tonight/internal/core/security/token"
)

func (s *AuthService) Login(
	ctx context.Context,
	email string,
	password string,
) (LoginResult, error) {
	email, err := validateEmail(email)
	if err != nil {
		return LoginResult{}, err
	}

	if password == "" {
		return LoginResult{}, core_errors.ErrInvalidRequest
	}

	user, err := s.authRepository.GetCredentials(ctx, email)
	if errors.Is(err, core_errors.ErrNoRows) {
		return LoginResult{}, core_errors.ErrInvalidCredentials
	}
	if err != nil {
		return LoginResult{}, fmt.Errorf("get credentials: %w", err)
	}

	if user.Email == "" || user.PasswordHash == "" {
		return LoginResult{}, core_errors.ErrInvalidCredentials
	}

	verify, err := s.passwordHasher.Verify(password, user.PasswordHash)
	if err != nil {
		return LoginResult{}, fmt.Errorf("password verify: %w", err)
	}

	if !verify {
		return LoginResult{}, core_errors.ErrInvalidCredentials
	}

	sessionID := uuid.New()
	accessToken, accessTokenExpiresAt, err := s.accessTokenManager.GenerateAccessToken(user.ID, sessionID)
	if err != nil {
		return LoginResult{}, fmt.Errorf("create access token: %w", err)
	}

	refreshToken, err := core_token.GenerateRefreshToken()
	if err != nil {
		return LoginResult{}, fmt.Errorf("generate refresh token: %w", err)
	}

	refreshTokenHash := core_token.HashRefreshToken(refreshToken)

	timeToSaveRefreshToken := time.Now().UTC()
	refreshTokenExpiresAt := timeToSaveRefreshToken.Add(refreshTokenTTL)
	if err := s.authRepository.SaveSession(ctx, sessionID, user.ID, refreshTokenHash, user.PasswordHash, timeToSaveRefreshToken, refreshTokenExpiresAt); err != nil {
		if errors.Is(err, core_errors.ErrUnauthorized) {
			return LoginResult{}, core_errors.ErrInvalidCredentials
		}
		return LoginResult{}, fmt.Errorf("save session: %w", err)
	}

	return LoginResult{
		UserID:                user.ID,
		AccessToken:           accessToken,
		AccessTokenExpiresAt:  accessTokenExpiresAt,
		RefreshToken:          refreshToken,
		RefreshTokenExpiresAt: refreshTokenExpiresAt,
	}, nil
}
