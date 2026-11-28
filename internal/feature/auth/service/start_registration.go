package auth_service

import (
	"context"
	"errors"
	"fmt"
	"math"
	"net/mail"
	"strings"
	"time"
	"unicode/utf8"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	"github.com/poponyas/Tonight/internal/core/registration"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
)

func (s *AuthService) StartRegistration(
	ctx context.Context,
	email string,
	password string,
) (StartRegistrationResult, error) {
	email, err := validateEmail(email)
	if err != nil {
		return StartRegistrationResult{}, err
	}

	if err := validatePassword(password); err != nil {
		return StartRegistrationResult{}, err
	}

	emailIsExists, err := s.authRepository.ExistsByEmail(ctx, email)
	if err != nil {
		return StartRegistrationResult{}, err
	}

	if emailIsExists {
		return StartRegistrationResult{}, core_errors.ErrEmailExists
	}

	passwordHash, err := s.passwordHasher.Hash(password)
	if err != nil {
		return StartRegistrationResult{}, fmt.Errorf("password hash: %w", err)
	}

	token, err := registration.GenerateToken()
	if err != nil {
		return StartRegistrationResult{}, fmt.Errorf("generate token: %w", err)
	}

	tokenHash := registration.HashToken(token)
	code, err := registration.GenerateCode()
	if err != nil {
		return StartRegistrationResult{}, fmt.Errorf("generate code: %w", err)
	}
	codeHash, err := registration.HashCode(s.codeSecret, tokenHash, code)
	if err != nil {
		return StartRegistrationResult{}, fmt.Errorf("hash code: %w", err)
	}

	now := time.Now()
	expiresAt := now.Add(time.Hour * 24)
	codeExpiresAt := now.Add(time.Minute * 10)
	params := auth_repository.CreateRegistrationAttemptParams{
		Email:         email,
		PasswordHash:  passwordHash,
		TokenHash:     tokenHash,
		CodeHash:      codeHash,
		ExpiresAt:     expiresAt,
		CodeExpiresAt: codeExpiresAt,
	}

	registrationID, err := s.authRepository.CreateRegistrationAttempt(ctx, params)
	if err != nil {
		return StartRegistrationResult{}, fmt.Errorf("create registration attempt: %w", err)
	}

	if err := s.emailSender.SendRegistrationCode(ctx, email, code); err != nil {
		return StartRegistrationResult{}, fmt.Errorf("send registration code: %w", err)
	}

	if err := s.authRepository.SentCodeSuccessfully(ctx, registrationID); err != nil {
		return StartRegistrationResult{}, fmt.Errorf("mark registration code sent: %w", err)
	}

	attempt, err := s.authRepository.CheckRegistrationCredentials(ctx, registrationID)
	if err != nil {
		return StartRegistrationResult{}, fmt.Errorf("credentials: %w", err)
	}

	if attempt.LastCodeSentAt == nil {
		return StartRegistrationResult{}, errors.New("registration code sent time is missing")
	}

	return StartRegistrationResult{
		RegistrationToken:  token,
		ExpiresAt:          attempt.ExpiresAt,
		CodeExpiresAt:      attempt.CodeExpiresAt,
		ResendAfterSeconds: resendAfterSeconds(*attempt.LastCodeSentAt, time.Now()),
	}, nil
}

func resendAfterSeconds(sentAt, now time.Time) int {
	return max(0, int(math.Ceil(sentAt.Add(time.Minute).Sub(now).Seconds())))
}

func validateEmail(value string) (string, error) {
	email := strings.TrimSpace(value)

	if email == "" || len(email) > 254 {
		return "", core_errors.ErrInvalidEmail
	}

	address, err := mail.ParseAddress(email)
	if err != nil || address.Address != email {
		return "", core_errors.ErrInvalidEmail
	}

	return email, nil
}

func validatePassword(password string) error {
	if utf8.RuneCountInString(password) < 8 {
		return core_errors.ErrInvalidPassword
	}

	return nil
}
