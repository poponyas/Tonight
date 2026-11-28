package auth_service

import (
	"context"
	"fmt"
	"strings"
	"time"
	"unicode/utf8"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	"github.com/poponyas/Tonight/internal/core/registration"
	core_token "github.com/poponyas/Tonight/internal/core/security/token"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
)

func (s *AuthService) CompleteRegistration(
	ctx context.Context,
	registrationToken string,
	displayName string,
	cityID int64,
	bio *string,
	interestIDs []int64,
) (CompleteRegistrationResult, error) {
	if strings.TrimSpace(registrationToken) == "" {
		return CompleteRegistrationResult{}, fmt.Errorf("registration token can't be empty: %w", core_errors.ErrInvalidRequest)
	}

	displayName = strings.TrimSpace(displayName)
	if length := utf8.RuneCountInString(displayName); length < 1 || length > 80 {
		return CompleteRegistrationResult{}, fmt.Errorf("display name must contain between 1 and 80 characters: %w", core_errors.ErrInvalidRequest)
	}

	if cityID <= 0 {
		return CompleteRegistrationResult{}, fmt.Errorf("city ID must be positive: %w", core_errors.ErrInvalidRequest)
	}

	if bio != nil && utf8.RuneCountInString(*bio) > 500 {
		return CompleteRegistrationResult{}, fmt.Errorf("bio can't contain more than 500 characters: %w", core_errors.ErrInvalidRequest)
	}

	seen := make(map[int64]struct{}, len(interestIDs))
	for _, id := range interestIDs {
		if id <= 0 {
			return CompleteRegistrationResult{}, fmt.Errorf("interest IDs must be positive: %w", core_errors.ErrInvalidRequest)
		}
		if _, exists := seen[id]; exists {
			return CompleteRegistrationResult{}, fmt.Errorf("interest IDs must be unique: %w", core_errors.ErrInvalidRequest)
		}
		seen[id] = struct{}{}
	}

	userID, sessionID := uuid.New(), uuid.New()

	accessToken, accessTokenExpiresAt, err := s.accessTokenManager.GenerateAccessToken(userID, sessionID)
	if err != nil {
		return CompleteRegistrationResult{}, fmt.Errorf("generate access token: %w", err)
	}

	refreshToken, err := core_token.GenerateRefreshToken()
	if err != nil {
		return CompleteRegistrationResult{}, fmt.Errorf("generate refresh token: %w", err)
	}

	refreshHash := core_token.HashRefreshToken(refreshToken)
	refreshTokenExpiresAt := time.Now().UTC().Add(refreshTokenTTL)

	registrationTokenHash := registration.HashToken(registrationToken)
	params := auth_repository.CompleteRegistrationParams{
		UserID:                userID,
		SessionID:             sessionID,
		RegistrationTokenHash: registrationTokenHash,
		RefreshTokenHash:      refreshHash,
		RefreshTokenExpiresAt: refreshTokenExpiresAt,
		DisplayName:           displayName,
		CityID:                cityID,
		Bio:                   bio,
		InterestIDs:           interestIDs,
	}
	if err := s.authRepository.CompleteRegistration(ctx, params); err != nil {
		return CompleteRegistrationResult{}, fmt.Errorf("complete registration: %w", err)
	}

	return CompleteRegistrationResult{
		UserID:                userID,
		AccessToken:           accessToken,
		AccessTokenExpiresAt:  accessTokenExpiresAt,
		RefreshToken:          refreshToken,
		RefreshTokenExpiresAt: refreshTokenExpiresAt,
	}, nil
}
