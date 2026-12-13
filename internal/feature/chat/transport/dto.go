package activity_chat_transport

import (
	core_response "github.com/poponyas/Tonight/internal/core/response"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
)

type SendMessageInput struct {
	Text string `json:"text"`
}

type ChatEventOutput struct {
	Type    string                    `json:"type"`
	Message *ChatMessage              `json:"message,omitempty"`
	Error   *core_response.ErrMessage `json:"error,omitempty"`
}

type ChatMessage struct {
	ID        int64  `json:"id"`
	UserID    string `json:"user_id"`
	RoomID    int64  `json:"room_id"`
	Text      string `json:"text"`
	CreatedAt string `json:"created_at"`
}

type GetHistoryOutput struct {
	Messages     []ChatMessage `json:"messages"`
	HasMore      bool          `json:"has_more"`
	NextBeforeID int64         `json:"next_before_id"`
}

func newGetHistoryOutput(response *chatpb.HistoryResponse) GetHistoryOutput {
	messages := make([]ChatMessage, 0, len(response.GetMessages()))
	for _, message := range response.GetMessages() {
		messages = append(messages, newChatMessage(message))
	}
	return GetHistoryOutput{
		Messages:     messages,
		HasMore:      response.GetHasMore(),
		NextBeforeID: response.GetNextBeforeId(),
	}
}

func newChatMessage(message *chatpb.ChatMessage) ChatMessage {
	return ChatMessage{
		ID:        message.GetId(),
		UserID:    message.GetUserId(),
		RoomID:    message.GetRoomId(),
		Text:      message.GetText(),
		CreatedAt: message.GetCreatedAt(),
	}
}
