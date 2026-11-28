package auth_transport

import (
	"encoding/json/v2"
	"net/http"

	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (h *AuthHTTPTransport) CompleteRegistration(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	r.Body = http.MaxBytesReader(rw, r.Body, maxBytesRead)
	defer r.Body.Close()

	var input CompleteRegistrationInput
	if err := json.UnmarshalRead(r.Body, &input, json.RejectUnknownMembers(true)); err != nil {
		responseHandler.DecodeError(err)
		return
	}

	result, err := h.authService.CompleteRegistration(
		ctx,
		input.RegistrationToken,
		input.DisplayName,
		input.CityID,
		input.Bio,
		input.InterestIDs,
	)
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(result, http.StatusOK)
}
