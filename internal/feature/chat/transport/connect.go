package activity_chat_transport

import (
	"context"
	"errors"
	"fmt"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/google/uuid"
	"github.com/gorilla/websocket"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
	"go.uber.org/zap"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

const (
	chatHandshakeTimeout = 5 * time.Second
	chatWriteTimeout     = 5 * time.Second
	chatPongTimeout      = 60 * time.Second
	chatPingInterval     = 25 * time.Second
	maxChatRequestSize   = 32 << 10
)

func (t *HTTPActivityChatTransport) Connect(rw http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithCancel(r.Context())
	defer cancel()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	activityID, err := core_frompath.GetInt64FromPath(r, "activity_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}
	credentials := strings.Fields(r.Header.Get("Authorization"))
	if len(credentials) != 2 || !strings.EqualFold(credentials[0], "Bearer") {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}
	accessToken := credentials[1]
	if !websocket.IsWebSocketUpgrade(r) {
		responseHandler.ErrorResponse(core_errors.ErrInvalidRequest)
		return
	}

	stream, err := t.openChatStream(ctx, activityID, session.UserID)
	if err != nil {
		if ctx.Err() != nil {
			return
		}
		if status.Code(err) == codes.Unavailable || status.Code(err) == codes.DeadlineExceeded {
			log.Warn("connect chat stream", zap.Error(err))
			err = errors.Join(core_errors.ErrServiceUnavailable, err)
		}
		responseHandler.ErrorResponse(err)
		return
	}
	if err := t.checkChatAccess(ctx, activityID, session.UserID, accessToken); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	upgrader := websocket.Upgrader{HandshakeTimeout: chatHandshakeTimeout}
	conn, err := upgrader.Upgrade(rw, r, nil)
	if err != nil {
		_ = stream.CloseSend()
		return
	}
	var workers sync.WaitGroup
	defer func() {
		cancel()
		_ = conn.Close()
		workers.Wait()
		_ = stream.CloseSend()
	}()

	conn.SetReadLimit(maxChatRequestSize)
	if err := conn.SetReadDeadline(time.Now().Add(chatPongTimeout)); err != nil {
		return
	}
	conn.SetPongHandler(func(string) error {
		return conn.SetReadDeadline(time.Now().Add(chatPongTimeout))
	})
	if err := writeChatEvent(conn, ChatEventOutput{Type: "joined"}); err != nil {
		return
	}

	errorsCh := make(chan error, 2)
	workers.Add(2)
	go func() {
		defer workers.Done()
		errorsCh <- t.readClientMessages(ctx, conn, stream, activityID, session.UserID, accessToken)
	}()
	go func() {
		defer workers.Done()
		errorsCh <- forwardServerEvents(conn, stream)
	}()

	ticker := time.NewTicker(chatPingInterval)
	defer ticker.Stop()
	var connectionErr error
loop:
	for {
		select {
		case connectionErr = <-errorsCh:
			break loop
		case <-ctx.Done():
			connectionErr = ctx.Err()
			break loop
		case <-ticker.C:
			if err := t.checkChatAccess(ctx, activityID, session.UserID, accessToken); err != nil {
				connectionErr = err
				break loop
			}
			if err := conn.WriteControl(websocket.PingMessage, nil, time.Now().Add(chatWriteTimeout)); err != nil {
				connectionErr = err
				break loop
			}
		}
	}

	closeCode, reason := chatCloseReason(connectionErr)
	if closeCode == websocket.CloseInternalServerErr && ctx.Err() == nil {
		log.Warn("chat connection ended", zap.Int64("activity_id", activityID), zap.Error(connectionErr))
	}
	_ = conn.WriteControl(websocket.CloseMessage, websocket.FormatCloseMessage(closeCode, reason), time.Now().Add(chatWriteTimeout))
}

func (t *HTTPActivityChatTransport) checkChatAccess(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
	accessToken string,
) error {
	session, err := t.authenticator.Authenticate(ctx, accessToken)
	if err != nil {
		return fmt.Errorf("authenticate chat session: %w", err)
	}
	if session.UserID != userID {
		return core_errors.ErrUnauthorized
	}
	access, err := t.activityChatService.GetChatAccess(ctx, activityID, userID)
	if err != nil {
		return err
	}
	if !access {
		return core_errors.ErrChatForbidden
	}
	return nil
}

func (t *HTTPActivityChatTransport) openChatStream(
	ctx context.Context,
	activityID int64,
	userID uuid.UUID,
) (chatpb.ChatService_ConnectClient, error) {
	type result struct {
		stream chatpb.ChatService_ConnectClient
		err    error
	}
	ready := make(chan result, 1)
	go func() {
		stream, err := t.activityChatService.Connect(ctx, activityID, userID)
		if err != nil {
			ready <- result{err: err}
			return
		}
		event, err := stream.Recv()
		if err != nil {
			ready <- result{err: fmt.Errorf("receive chat join confirmation: %w", err)}
			return
		}
		if !event.GetJoined() {
			ready <- result{err: fmt.Errorf("chat join was not confirmed: %w", core_errors.ErrServiceUnavailable)}
			return
		}
		ready <- result{stream: stream}
	}()

	timer := time.NewTimer(chatHandshakeTimeout)
	defer timer.Stop()
	select {
	case outcome := <-ready:
		return outcome.stream, outcome.err
	case <-timer.C:
		return nil, core_errors.ErrServiceUnavailable
	case <-ctx.Done():
		return nil, ctx.Err()
	}
}
