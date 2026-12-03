package profile_transport

import (
	"encoding/json/v2"
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
	profile_service "github.com/poponyas/Tonight/internal/feature/profile/service"
)

func (t *HTTPProfileTransport) PatchProfile(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}

	r.Body = http.MaxBytesReader(rw, r.Body, maxBytesRead)
	defer r.Body.Close()

	var input *PatchInput
	if err := json.UnmarshalRead(r.Body, &input, json.RejectUnknownMembers(true)); err != nil {
		responseHandler.DecodeError(err)
		return
	}
	if input == nil {
		responseHandler.DecodeError(core_errors.ErrInvalidRequest)
		return
	}

	result, err := t.profileService.PatchProfile(ctx, session.UserID, profile_service.PatchProfileInput{
		DisplayName: input.DisplayName,
		CityID:      input.CityID,
		Bio:         input.Bio,
	})
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(newProfileDTO(result), http.StatusOK)
}
