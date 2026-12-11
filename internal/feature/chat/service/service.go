package activity_chat_service

import (
	"context"

	"github.com/google/uuid"
)

type ActivityChatService struct {
	activityChatRepository ActivityChatRepository
}

type ActivityChatRepository interface {
	GetChatAccess(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
	) (bool, error)
}

func NewActivityChatService(
	activityChatRepository ActivityChatRepository,
) *ActivityChatService {
	return &ActivityChatService{
		activityChatRepository: activityChatRepository,
	}
}
