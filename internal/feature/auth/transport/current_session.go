package auth_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *AuthHTTPTransport) CurrentSession(w http.ResponseWriter, r *http.Request) {
	response := core_response.NewResponseHandler(w, core_logger.FromContext(r.Context()))
	session, ok := core_middlewares.AuthFromContext(r.Context())
	if !ok {
		response.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}
	response.JSONResponse(session, http.StatusOK)
}
