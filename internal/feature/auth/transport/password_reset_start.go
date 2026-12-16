package auth_transport

import (
	"encoding/json/v2"
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *AuthHTTPTransport) StartPasswordReset(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	r.Body = http.MaxBytesReader(rw, r.Body, maxBytesRead)
	defer r.Body.Close()

	var input *PasswordResetStartInput
	if err := json.UnmarshalRead(r.Body, &input, json.RejectUnknownMembers(true)); err != nil {
		responseHandler.DecodeError(err)
		return
	}
	if input == nil {
		responseHandler.DecodeError(core_errors.ErrInvalidRequest)
		return
	}

	if err := t.authService.StartPasswordReset(ctx, input.Email); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(
		PasswordResetStartOutput{
			Message: "Если аккаунт существует, инструкция отправлена на почту",
		}, http.StatusAccepted,
	)
}
