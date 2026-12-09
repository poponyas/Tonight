package domain

import "github.com/google/uuid"

type ActivityParticipant struct {
	UserID          uuid.UUID
	DisplayName     string
	AvatarObjectKey *string
}

type ActivityParticipantsFilter struct {
	Limit  *int
	Offset *int
}

type ActivityParticipantsQuery struct {
	Limit  int
	Offset int
}
