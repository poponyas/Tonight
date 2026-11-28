package auth_service

import (
	"time"

	"github.com/google/uuid"
)

type StartRegistrationResult struct {
	RegistrationToken  string    `json:"registration_token"`
	ExpiresAt          time.Time `json:"expires_at"`
	CodeExpiresAt      time.Time `json:"code_expires_at"`
	ResendAfterSeconds int       `json:"resend_after_seconds"`
}

type CompleteRegistrationResult struct {
	UserID                uuid.UUID `json:"user_id"`
	AccessToken           string    `json:"access_token"`
	AccessTokenExpiresAt  time.Time `json:"access_token_expires_at"`
	RefreshToken          string    `json:"refresh_token"`
	RefreshTokenExpiresAt time.Time `json:"refresh_token_expires_at"`
}

type LoginResult struct {
	UserID                uuid.UUID `json:"user_id"`
	AccessToken           string    `json:"access_token"`
	AccessTokenExpiresAt  time.Time `json:"access_token_expires_at"`
	RefreshToken          string    `json:"refresh_token"`
	RefreshTokenExpiresAt time.Time `json:"refresh_token_expires_at"`
}

type RefreshTokenResult struct {
	UserID                uuid.UUID `json:"user_id"`
	AccessToken           string    `json:"access_token"`
	AccessTokenExpiresAt  time.Time `json:"access_token_expires_at"`
	RefreshToken          string    `json:"refresh_token"`
	RefreshTokenExpiresAt time.Time `json:"refresh_token_expires_at"`
}
