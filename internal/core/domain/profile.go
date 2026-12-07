package domain

import (
	"time"

	"github.com/google/uuid"
)

type Profile struct {
	UserID          uuid.UUID
	DisplayName     string
	CityID          int64
	Bio             *string
	UpdatedAt       time.Time
	AvatarObjectKey *string
	Interests       []Interest
}
