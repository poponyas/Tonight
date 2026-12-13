package activity_chat_service

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
)

func (s *ActivityChatService) Connect(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
) (chatpb.ChatService_ConnectClient, error) {
	if activityID <= 0 {
		return nil, core_errors.ErrInvalidRequest
	}

	if userID == uuid.Nil {
		return nil, core_errors.ErrUnauthorized
	}

	access, err := s.activityChatRepository.GetChatAccess(
		ctx,
		activityID,
		userID,
	)
	if err != nil {
		return nil, fmt.Errorf("get chat access: %w", err)
	}
	if !access {
		return nil, core_errors.ErrChatForbidden
	}

	stream, err := s.chatServiceClient.Connect(ctx)
	if err != nil {
		return nil, fmt.Errorf("open chat stream: %w", err)
	}
	if err := stream.Send(&chatpb.ClientEvent{
		Event: &chatpb.ClientEvent_Join{
			Join: &chatpb.JoinRoom{
				UserId: userID.String(),
				RoomId: activityID,
			},
		},
	}); err != nil {
		_ = stream.CloseSend()
		return nil, fmt.Errorf("send chat join: %w", err)
	}

	return stream, nil
}
