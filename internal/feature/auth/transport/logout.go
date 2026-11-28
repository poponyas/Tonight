package auth_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *AuthHTTPTransport) Logout(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	session, ok := core_middlewares.AuthFromContext(r.Context())
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}

	userID := session.UserID
	sessionID := session.SessionID

	if err := t.authService.Logout(ctx, userID, sessionID); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.NoContent()
}
