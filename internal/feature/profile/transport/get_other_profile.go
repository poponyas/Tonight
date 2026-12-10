package profile_transport

import (
	"net/http"

	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPProfileTransport) GetOtherProfile(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	userID, err := core_frompath.GetUUIDFromPath(r, "user_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	result, err := t.profileService.GetOtherProfile(ctx, userID)
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(newProfileDTO(result), http.StatusOK)
}
