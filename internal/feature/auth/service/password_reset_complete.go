package auth_service

import (
	"context"
	"crypto/hmac"
	"fmt"
	"time"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	"github.com/poponyas/Tonight/internal/core/registration"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
)

func (s *AuthService) CompletePasswordReset(ctx context.Context, email, code, newPassword string) error {
	email, err := validateEmail(email)
	if err != nil {
		return err
	}
	if len(code) != 6 {
		return fmt.Errorf("code must contain exactly 6 digits: %w", core_errors.ErrInvalidRequest)
	}
	for i := range len(code) {
		if code[i] < '0' || code[i] > '9' {
			return fmt.Errorf("code must contain exactly 6 digits: %w", core_errors.ErrInvalidRequest)
		}
	}
	if err := validatePassword(newPassword); err != nil {
		return err
	}

	var verificationErr error
	err = s.authRepository.CompletePasswordReset(ctx, email, func(attempt *auth_repository.PasswordResetAttemptModel) (string, error) {
		if attempt.UsedAt != nil || !time.Now().Before(attempt.ExpiresAt) || attempt.FailedCodeAttempts >= 5 {
			return "", core_errors.ErrInvalidPasswordReset
		}
		codeHash, err := registration.HashPasswordResetCode(s.codeSecret, attempt.UserID.String(), code)
		if err != nil {
			return "", fmt.Errorf("hash password reset code: %w", err)
		}
		if !hmac.Equal([]byte(codeHash), []byte(attempt.CodeHash)) {
			attempt.FailedCodeAttempts++
			verificationErr = core_errors.ErrInvalidPasswordReset
			return "", nil
		}
		passwordHash, err := s.passwordHasher.Hash(newPassword)
		if err != nil {
			return "", fmt.Errorf("hash reset password: %w", err)
		}
		if err := ctx.Err(); err != nil {
			return "", err
		}
		now := time.Now().UTC().Truncate(time.Microsecond)
		if !now.Before(attempt.ExpiresAt) {
			return "", core_errors.ErrInvalidPasswordReset
		}
		attempt.UsedAt = &now
		return passwordHash, nil
	})
	if err != nil {
		return fmt.Errorf("complete password reset: %w", err)
	}
	return verificationErr
}
