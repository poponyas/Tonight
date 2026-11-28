package auth_transport

import (
	"encoding/json/v2"
	"net/http"

	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *AuthHTTPTransport) UserSendCode(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	r.Body = http.MaxBytesReader(rw, r.Body, maxBytesRead)
	defer r.Body.Close()

	var input UserCodeInput
	if err := json.UnmarshalRead(r.Body, &input, json.RejectUnknownMembers(true)); err != nil {
		responseHandler.DecodeError(err)
		return
	}

	if err := t.authService.VerifyCode(ctx, input.RegistrationToken, input.Code); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.NoContent()
}
