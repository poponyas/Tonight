package auth_service

import (
	"context"
	"errors"
	"fmt"
	"time"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	"github.com/poponyas/Tonight/internal/core/registration"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
	"go.uber.org/zap"
)

const passwordResetCodeTTL = 10 * time.Minute

func (s *AuthService) StartPasswordReset(
	ctx context.Context,
	email string,
) error {
	email, err := validateEmail(email)
	if err != nil {
		return err
	}
	if err := ctx.Err(); err != nil {
		return err
	}
	select {
	case <-s.passwordResetDone:
		return core_errors.ErrServiceUnavailable
	default:
	}
	select {
	case s.passwordResetQueue <- email:
		return nil
	case <-ctx.Done():
		return ctx.Err()
	default:
		return core_errors.ErrServiceUnavailable
	}
}

func (s *AuthService) RunPasswordResetSender(ctx context.Context, log *core_logger.Logger) {
	defer close(s.passwordResetDone)
	for {
		if ctx.Err() != nil {
			return
		}
		select {
		case <-ctx.Done():
			return
		case email := <-s.passwordResetQueue:
			sendCtx, cancel := context.WithTimeout(ctx, 15*time.Second)
			err := s.sendPasswordResetCode(sendCtx, email)
			cancel()
			if err != nil && log != nil {
				log.Error("process password reset request", zap.Error(err))
			}
		}
	}
}

func (s *AuthService) sendPasswordResetCode(ctx context.Context, email string) error {
	user, err := s.authRepository.GetCredentials(ctx, email)
	if errors.Is(err, core_errors.ErrNoRows) {
		return nil
	}
	if err != nil {
		return fmt.Errorf("get password reset user: %w", err)
	}
	code, err := registration.GenerateCode()
	if err != nil {
		return fmt.Errorf("generate password reset code: %w", err)
	}
	codeHash, err := registration.HashPasswordResetCode(s.codeSecret, user.ID.String(), code)
	if err != nil {
		return fmt.Errorf("hash password reset code: %w", err)
	}
	attemptID, created, err := s.authRepository.CreatePasswordResetAttempt(ctx, auth_repository.CreatePasswordResetAttemptParams{
		UserID:    user.ID,
		Email:     email,
		CodeHash:  codeHash,
		ExpiresAt: time.Now().Add(passwordResetCodeTTL),
	})
	if err != nil {
		return fmt.Errorf("create password reset attempt: %w", err)
	}
	if !created {
		return nil
	}
	if err := s.emailSender.SendPasswordResetCode(ctx, email, code); err != nil {
		return fmt.Errorf("send password reset code: %w", err)
	}
	if err := s.authRepository.MarkPasswordResetCodeSent(ctx, attemptID); err != nil {
		return fmt.Errorf("mark password reset code sent: %w", err)
	}
	return nil
}
