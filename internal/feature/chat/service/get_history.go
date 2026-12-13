package activity_chat_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
)

func (s *ActivityChatService) GetHistory(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
	beforeID int64,
	limit int32,
) (*chatpb.HistoryResponse, error) {
	if userID == uuid.Nil {
		return nil, core_errors.ErrUnauthorized
	}

	if activityID <= 0 {
		return nil, core_errors.ErrInvalidRequest
	}

	if beforeID < 0 {
		return nil, core_errors.ErrInvalidRequest
	}

	if limit == 0 {
		limit = 50
	}
	if limit < 1 || limit > 100 {
		return nil, fmt.Errorf("limit must be between 1 and 100: %w", core_errors.ErrInvalidRequest)
	}

	access, err := s.activityChatRepository.GetChatAccess(
		ctx,
		activityID,
		userID,
	)
	if err != nil {
		return nil, err
	}

	if !access {
		return nil, core_errors.ErrChatForbidden
	}

	historyRequest := chatpb.HistoryRequest{
		RoomId:   activityID,
		BeforeId: beforeID,
		Limit:    limit,
	}

	ctx, cancel := context.WithTimeout(ctx, 5*time.Second)
	defer cancel()

	response, err := s.chatServiceClient.GetHistory(
		ctx,
		&historyRequest,
	)
	if err != nil {
		return nil, fmt.Errorf("get history grpc: %w", err)
	}

	return response, nil
}
