package auth_service

import (
	"context"
	"crypto/hmac"
	"errors"
	"fmt"
	"time"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	"github.com/poponyas/Tonight/internal/core/registration"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
)

func (s *AuthService) VerifyCode(
	ctx context.Context,
	token string,
	code string,
) error {
	if token == "" || code == "" {
		return fmt.Errorf("token or code can't be empty: %w", core_errors.ErrInvalidRequest)
	}
	if len(code) != 6 {
		return fmt.Errorf("code must contain exactly 6 digits: %w", core_errors.ErrInvalidRequest)
	}
	for i := range len(code) {
		if code[i] < '0' || code[i] > '9' {
			return fmt.Errorf("code must contain exactly 6 digits: %w", core_errors.ErrInvalidRequest)
		}
	}

	tokenHash := registration.HashToken(token)
	codeHash, err := registration.HashCode(s.codeSecret, tokenHash, code)
	if err != nil {
		return fmt.Errorf("hash code: %w", err)
	}

	var verificationErr error
	err = s.authRepository.UpdateRegistrationAttempt(ctx, tokenHash, func(attempt *auth_repository.RegistrationAttemptModel) error {
		now := time.Now()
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
		if !now.Before(attempt.CodeExpiresAt) {
			return core_errors.ErrCodeExpired
		}
		if attempt.FailedCodeAttempts >= 5 {
			return core_errors.ErrCodeAttemptsExceeded
		}
		if attempt.CodeHash == nil {
			return errors.New("registration code hash is missing")
		}
		if !hmac.Equal([]byte(codeHash), []byte(*attempt.CodeHash)) {
			attempt.FailedCodeAttempts++
			verificationErr = core_errors.ErrInvalidCode
			return nil
		}

		attempt.Status = "verified"
		return nil
	})
	if errors.Is(err, core_errors.ErrNoRows) {
		return core_errors.ErrRegistrationNotFound
	}
	if err != nil {
		return fmt.Errorf("verify registration code: %w", err)
	}

	return verificationErr
}
