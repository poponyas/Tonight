package auth_repository

import (
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type RegistrationAttemptModel struct {
	ID                 uuid.UUID
	TokenHash          string
	Email              string
	PasswordHash       string
	CodeHash           *string
	CodeExpiresAt      time.Time
	LastCodeSentAt     *time.Time
	FailedCodeAttempts int
	Status             string
	CreatedAt          time.Time
	ExpiresAt          time.Time
}

type PasswordResetAttemptModel struct {
	ID                 uuid.UUID
	UserID             uuid.UUID
	CodeHash           string
	FailedCodeAttempts int
	CreatedAt          time.Time
	ExpiresAt          time.Time
	LastCodeSentAt     *time.Time
	UsedAt             *time.Time
}

type CompleteRegistrationParams struct {
	UserID                uuid.UUID
	SessionID             uuid.UUID
	RegistrationTokenHash string
	RefreshTokenHash      string
	RefreshTokenExpiresAt time.Time
	DisplayName           string
	CityID                int64
	Bio                   *string
	InterestIDs           []int64
}

type UserModel struct {
	UserID       uuid.UUID `db:"id"`
	Email        string
	PasswordHash string
	Role         domain.UserRole
	CreatedAt    time.Time
	DeletedAt    *time.Time
}

type AuthSessionModel struct {
	SessionID uuid.UUID  `db:"id"`
	UserID    uuid.UUID  `db:"user_id"`
	TokenHash string     `db:"token_hash"`
	CreatedAt time.Time  `db:"created_at"`
	ExpiresAt time.Time  `db:"expires_at"`
	RevokedAt *time.Time `db:"revoked_at"`
}

func userModelToDomainUser(userModel UserModel) domain.User {
	return domain.User{
		ID:           userModel.UserID,
		Email:        userModel.Email,
		PasswordHash: userModel.PasswordHash,
		Role:         userModel.Role,
		CreatedAt:    userModel.CreatedAt,
		DeletedAt:    userModel.DeletedAt,
	}
}
