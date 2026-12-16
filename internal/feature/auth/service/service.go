package auth_service

import (
	"context"
	"encoding/base64"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/kelseyhightower/envconfig"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_token "github.com/poponyas/Tonight/internal/core/security/token"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
)

const refreshTokenTTL = 3 * 24 * time.Hour

type AuthService struct {
	authRepository     AuthRepository
	passwordHasher     Hasher
	emailSender        EmailSender
	accessTokenManager AccessTokenManager
	codeSecret         []byte
	passwordResetQueue chan string
	passwordResetDone  chan struct{}
}

type AuthRepository interface {
	CreatePasswordResetAttempt(
		ctx context.Context,
		params auth_repository.CreatePasswordResetAttemptParams,
	) (uuid.UUID, bool, error)
	MarkPasswordResetCodeSent(ctx context.Context, attemptID uuid.UUID) error
	CompletePasswordReset(
		ctx context.Context,
		email string,
		update func(*auth_repository.PasswordResetAttemptModel) (string, error),
	) error

	GetRegistrationAttemptByTokenHash(
		ctx context.Context,
		tokenHash string,
	) (auth_repository.RegistrationAttemptModel, error)

	CreateRegistrationAttempt(
		ctx context.Context,
		params auth_repository.CreateRegistrationAttemptParams,
	) (uuid.UUID, error)

	ExistsByEmail(ctx context.Context, email string) (bool, error)
	SentCodeSuccessfully(ctx context.Context, registrationID uuid.UUID) error
	CheckRegistrationCredentials(
		ctx context.Context,
		registrationID uuid.UUID,
	) (auth_repository.RegistrationAttemptModel, error)
	UpdateRegistrationAttempt(
		ctx context.Context,
		tokenHash string,
		check func(*auth_repository.RegistrationAttemptModel) error,
	) error
	CompleteRegistration(
		ctx context.Context,
		params auth_repository.CompleteRegistrationParams,
	) error
	GetCredentials(ctx context.Context, email string) (domain.User, error)
	GetActiveSession(ctx context.Context, userID, sessionID uuid.UUID) (domain.AuthSession, error)
	SaveSession(ctx context.Context, sessionID, userID uuid.UUID, refreshTokenHash, expectedPasswordHash string, createdAt, expiresAt time.Time) error
	RefreshCodeHash(ctx context.Context, tokenHash string, update func(*auth_repository.RegistrationAttemptModel) error) error
	RotateRefreshToken(
		ctx context.Context,
		refreshTokenHash string,
		rotate func(auth_repository.AuthSessionModel) (string, error),
	) error

	Logout(
		ctx context.Context,
		userID uuid.UUID,
		sessionID uuid.UUID,
	) error
}

type AccessTokenManager interface {
	GenerateAccessToken(
		userID uuid.UUID,
		sessionID uuid.UUID,
	) (string, time.Time, error)
	ParseAccessToken(tokenString string) (*core_token.AccessToken, error)
}
type Hasher interface {
	Hash(password string) (string, error)
	Verify(password, encodedHash string) (bool, error)
}

type EmailSender interface {
	SendRegistrationCode(ctx context.Context, email string, code string) error
	SendPasswordResetCode(ctx context.Context, email string, code string) error
}

func NewAuthService(
	authRepository AuthRepository,
	passwordHasher Hasher,
	emailSender EmailSender,
	manager AccessTokenManager,
) (*AuthService, error) {
	var config struct {
		Code string `envconfig:"CODE" required:"true"`
	}
	if err := envconfig.Process("REGISTRATION", &config); err != nil {
		return nil, fmt.Errorf("registration config: %w", err)
	}

	codeSecret, err := base64.StdEncoding.Strict().DecodeString(config.Code)
	if err != nil {
		return nil, fmt.Errorf("decode registration code secret: %w", err)
	}
	if len(codeSecret) < 32 {
		return nil, fmt.Errorf("registration code secret must be at least 32 bytes")
	}
	return &AuthService{
		authRepository:     authRepository,
		passwordHasher:     passwordHasher,
		emailSender:        emailSender,
		accessTokenManager: manager,
		codeSecret:         codeSecret,
		passwordResetQueue: make(chan string, 32),
		passwordResetDone:  make(chan struct{}),
	}, nil
}
