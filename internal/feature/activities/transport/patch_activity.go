package activities_transport

import (
	"encoding/json/v2"
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivitiesTransport) PatchActivity(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	activityID, err := core_frompath.GetInt64FromPath(r, "activity_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}

	r.Body = http.MaxBytesReader(rw, r.Body, maxBytesRead)
	defer r.Body.Close()

	var patchInput *PatchActivity
	if err := json.UnmarshalRead(r.Body, &patchInput, json.RejectUnknownMembers(true)); err != nil {
		responseHandler.DecodeError(err)
		return
	}
	if patchInput == nil {
		responseHandler.DecodeError(core_errors.ErrInvalidRequest)
		return
	}

	output, err := t.activitiesService.PatchActivity(
		ctx,
		patchActivityInputToDomain(*patchInput),
		session.UserID,
		activityID,
	)

	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(
		newActivityOutput(output),
		http.StatusOK,
	)
}
