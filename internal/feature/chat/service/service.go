package activity_chat_service

import (
	"context"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
)

type ActivityChatService struct {
	activityChatRepository ActivityChatRepository
	chatServiceClient      chatpb.ChatServiceClient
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
	chatServiceClient chatpb.ChatServiceClient,
) *ActivityChatService {
	return &ActivityChatService{
		activityChatRepository: activityChatRepository,
		chatServiceClient:      chatServiceClient,
	}
}
