package activity_chat_transport

import (
	"context"

	"github.com/google/uuid"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
)

type HTTPActivityChatTransport struct {
	activityChatService ActivityChatService
	authenticator       core_middlewares.Authenticator
}

type ActivityChatService interface {
	GetChatAccess(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
	) (bool, error)

	GetHistory(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
		beforeID int64,
		limit int32,
	) (*chatpb.HistoryResponse, error)

	Connect(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
	) (chatpb.ChatService_ConnectClient, error)
}

func NewHTTPActivityChatTransport(
	activityChatService ActivityChatService,
	authenticator core_middlewares.Authenticator,
) *HTTPActivityChatTransport {
	return &HTTPActivityChatTransport{
		activityChatService: activityChatService,
		authenticator:       authenticator,
	}
}
