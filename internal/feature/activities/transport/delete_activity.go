package activities_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivitiesTransport) DeleteActivity(rw http.ResponseWriter, r *http.Request) {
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

	if err := t.activitiesService.DeleteActivity(ctx, session.UserID, activityID); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.NoContent()
}
