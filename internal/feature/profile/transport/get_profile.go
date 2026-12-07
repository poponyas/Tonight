package profile_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPProfileTransport) GetProfile(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}

	result, err := t.profileService.GetProfile(ctx, session.UserID)
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(newProfileDTO(result), http.StatusOK)
}
