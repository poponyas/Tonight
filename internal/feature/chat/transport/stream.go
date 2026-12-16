package activity_chat_transport

import (
	"context"
	"encoding/json/v2"
	"errors"
	"fmt"
	"strings"
	"time"
	"unicode/utf8"

	"github.com/google/uuid"
	"github.com/gorilla/websocket"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_response "github.com/poponyas/Tonight/internal/core/response"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
)

func (t *HTTPActivityChatTransport) readClientMessages(
	ctx context.Context,
	conn *websocket.Conn,
	stream chatpb.ChatService_ConnectClient,
	activityID int64,
	userID uuid.UUID,
	accessToken string,
) error {
	for {
		messageType, data, err := conn.ReadMessage()
		if err != nil {
			return err
		}
		if messageType != websocket.TextMessage {
			return &websocket.CloseError{Code: websocket.CloseUnsupportedData, Text: "Only text messages are supported"}
		}
		var input SendMessageInput
		if err := json.Unmarshal(data, &input, json.RejectUnknownMembers(true)); err != nil {
			return fmt.Errorf("decode chat message: %w", core_errors.ErrInvalidRequest)
		}
		if strings.TrimSpace(input.Text) == "" || len(input.Text) > 16000 || !utf8.ValidString(input.Text) || utf8.RuneCountInString(input.Text) > 4000 {
			return core_errors.ErrInvalidRequest
		}
		if err := t.checkChatAccess(ctx, activityID, userID, accessToken); err != nil {
			return err
		}
		if err := stream.Send(&chatpb.ClientEvent{
			Event: &chatpb.ClientEvent_Send{
				Send: &chatpb.SendMessage{Text: input.Text},
			},
		}); err != nil {
			return fmt.Errorf("send chat message: %w", err)
		}
	}
}

func forwardServerEvents(conn *websocket.Conn, stream chatpb.ChatService_ConnectClient) error {
	for {
		event, err := stream.Recv()
		if err != nil {
			return fmt.Errorf("receive chat event: %w", err)
		}
		var output ChatEventOutput
		switch event.GetEvent().(type) {
		case *chatpb.ServerEvent_Message:
			message := event.GetMessage()
			if message == nil {
				return errors.New("chat server returned an empty message")
			}
			value := newChatMessage(message)
			output = ChatEventOutput{Type: "message", Message: &value}
		case *chatpb.ServerEvent_Error:
			body := core_response.ErrMessage{Error: "chat_error", Message: "Chat rejected the request"}
			switch event.GetError() {
			case "Message contains a blocked word":
				body = core_response.ErrMessage{Error: "message_blocked", Message: "Message contains a blocked word"}
			case "Invalid message text":
				body = core_response.ErrMessage{Error: "invalid_message", Message: "Invalid message text"}
			}
			output = ChatEventOutput{Type: "error", Error: &body}
		default:
			return errors.New("chat server returned an unexpected event")
		}
		if err := writeChatEvent(conn, output); err != nil {
			return err
		}
	}
}

func writeChatEvent(conn *websocket.Conn, output ChatEventOutput) error {
	data, err := json.Marshal(output)
	if err != nil {
		return fmt.Errorf("encode chat event: %w", err)
	}
	if err := conn.SetWriteDeadline(time.Now().Add(chatWriteTimeout)); err != nil {
		return err
	}
	return conn.WriteMessage(websocket.TextMessage, data)
}

func chatCloseReason(err error) (int, string) {
	var closeErr *websocket.CloseError
	switch {
	case errors.Is(err, core_errors.ErrChatForbidden), errors.Is(err, core_errors.ErrUnauthorized):
		return websocket.ClosePolicyViolation, "Chat access denied"
	case errors.Is(err, core_errors.ErrInvalidRequest):
		return websocket.ClosePolicyViolation, "Invalid chat message"
	case errors.Is(err, websocket.ErrReadLimit):
		return websocket.CloseMessageTooBig, "Message is too large"
	case errors.Is(err, context.Canceled):
		return websocket.CloseGoingAway, "Connection closed"
	case errors.As(err, &closeErr):
		switch closeErr.Code {
		case websocket.CloseNormalClosure, websocket.CloseGoingAway, websocket.CloseNoStatusReceived:
			return websocket.CloseNormalClosure, "Connection closed"
		case websocket.CloseUnsupportedData:
			return websocket.CloseUnsupportedData, "Only text messages are supported"
		}
	}
	return websocket.CloseInternalServerErr, "Chat connection interrupted"
}
