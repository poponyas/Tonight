package activities_transport

import (
	"net/http"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivitiesTransport) GetParticipants(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	response := core_response.NewResponseHandler(rw, core_logger.FromContext(ctx))
	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		response.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}
	activityID, err := core_frompath.GetInt64FromPath(r, "activity_id")
	if err != nil {
		response.ErrorResponse(err)
		return
	}
	limit, err := core_frompath.GetQueriesInt(r, "limit")
	if err != nil {
		response.ErrorResponse(err)
		return
	}
	offset, err := core_frompath.GetQueriesInt(r, "offset")
	if err != nil {
		response.ErrorResponse(err)
		return
	}
	result, err := t.activitiesService.GetParticipants(ctx, activityID, session.UserID, domain.ActivityParticipantsFilter{
		Limit:  limit,
		Offset: offset,
	})
	if err != nil {
		response.ErrorResponse(err)
		return
	}
	response.JSONResponse(newActivityParticipantsOutput(result), http.StatusOK)
}
