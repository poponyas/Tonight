package domain

import "github.com/google/uuid"

type AuthSession struct {
	UserID    uuid.UUID `json:"user_id"`
	SessionID uuid.UUID `json:"session_id"`
	Role      UserRole  `json:"role"`
}
