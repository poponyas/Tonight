package auth_transport

import (
	"encoding/json/v2"
	"net/http"

	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *AuthHTTPTransport) ResendCode(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	r.Body = http.MaxBytesReader(rw, r.Body, maxBytesRead)
	defer r.Body.Close()

	var input ResendCodeInput
	if err := json.UnmarshalRead(r.Body, &input, json.RejectUnknownMembers(true)); err != nil {
		responseHandler.DecodeError(err)
		return
	}

	if err := t.authService.ResendCode(ctx, input.RegistrationToken); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.NoContent()
}
