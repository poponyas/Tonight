package auth_service

import (
	"context"
	"errors"
	"fmt"
	"strings"
	"time"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	"github.com/poponyas/Tonight/internal/core/registration"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
)

func (s *AuthService) ResendCode(ctx context.Context, registrationToken string) error {
	if strings.TrimSpace(registrationToken) == "" {
		return core_errors.ErrInvalidRequest
	}

	tokenHash := registration.HashToken(registrationToken)
	var email, code string
	err := s.authRepository.RefreshCodeHash(ctx, tokenHash, func(attempt *auth_repository.RegistrationAttemptModel) error {
		now := time.Now().UTC()
		if !now.Before(attempt.ExpiresAt) {
			return core_errors.ErrRegistrationExpired
		}
		switch attempt.Status {
		case "pending":
		case "verified":
			return core_errors.ErrRegistrationAlreadyVerified
		case "completed":
			return core_errors.ErrRegistrationCompleted
		default:
			return fmt.Errorf("unexpected registration status: %q", attempt.Status)
		}

		var codeHash string
		for {
			var err error
			code, err = registration.GenerateCode()
			if err != nil {
				return fmt.Errorf("generate registration code: %w", err)
			}
			codeHash, err = registration.HashCode(s.codeSecret, tokenHash, code)
			if err != nil {
				return fmt.Errorf("hash registration code: %w", err)
			}
			if attempt.CodeHash == nil || codeHash != *attempt.CodeHash {
				break
			}
		}

		codeExpiresAt := now.Add(10 * time.Minute)
		if attempt.ExpiresAt.Before(codeExpiresAt) {
			codeExpiresAt = attempt.ExpiresAt
		}
		attempt.CodeHash = &codeHash
		attempt.CodeExpiresAt = codeExpiresAt
		attempt.FailedCodeAttempts = 0
		email = attempt.Email
		return nil
	})
	if errors.Is(err, core_errors.ErrNoRows) {
		return core_errors.ErrRegistrationNotFound
	}
	if err != nil {
		return fmt.Errorf("refresh registration code: %w", err)
	}

	if err := s.emailSender.SendRegistrationCode(ctx, email, code); err != nil {
		return fmt.Errorf("send registration code: %w", err)
	}
	return nil
}
