package auth_transport

import (
	"encoding/json/v2"
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *AuthHTTPTransport) CompletePasswordReset(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	responseHandler := core_response.NewResponseHandler(rw, core_logger.FromContext(ctx))
	r.Body = http.MaxBytesReader(rw, r.Body, maxBytesRead)
	defer r.Body.Close()

	var input *PasswordResetCompleteInput
	if err := json.UnmarshalRead(r.Body, &input, json.RejectUnknownMembers(true)); err != nil {
		responseHandler.DecodeError(err)
		return
	}
	if input == nil {
		responseHandler.DecodeError(core_errors.ErrInvalidRequest)
		return
	}
	if err := t.authService.CompletePasswordReset(ctx, input.Email, input.Code, input.NewPassword); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	responseHandler.NoContent()
}
