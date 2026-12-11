package auth_transport

import (
	"context"

	"github.com/google/uuid"
	auth_service "github.com/poponyas/Tonight/internal/feature/auth/service"
)

type AuthHTTPTransport struct {
	authService AuthService
}

type AuthService interface {
	StartRegistration(
		ctx context.Context,
		email string,
		password string,
	) (auth_service.StartRegistrationResult, error)
	VerifyCode(
		ctx context.Context,
		token string,
		code string,
	) error

	CompleteRegistration(
		ctx context.Context,
		RegistrationToken string,
		DisplayName string,
		CityID int64,
		Bio *string,
		InterestIDs []int64,
	) (auth_service.CompleteRegistrationResult, error)

	Login(
		ctx context.Context,
		email string,
		password string,
	) (auth_service.LoginResult, error)

	Logout(
		ctx context.Context,
		userID uuid.UUID,
		sessionID uuid.UUID,
	) error

	ResendCode(
		ctx context.Context,
		registrationToken string,
	) error

	StartPasswordReset(
		ctx context.Context,
		email string,
	) error
	CompletePasswordReset(ctx context.Context, email, code, newPassword string) error

	RefreshToken(
		ctx context.Context,
		refreshToken string,
	) (auth_service.RefreshTokenResult, error)
}

func NewAuthHTTPTransport(
	authService AuthService,
) *AuthHTTPTransport {
	return &AuthHTTPTransport{
		authService: authService,
	}
}
