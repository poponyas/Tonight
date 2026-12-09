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

func (t *HTTPActivitiesTransport) GetMyActivities(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}

	scope, err := core_frompath.GetQueriesString(r, "scope")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	limit, err := core_frompath.GetQueriesInt(r, "limit")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	offset, err := core_frompath.GetQueriesInt(r, "offset")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	page, err := t.activitiesService.GetMyActivities(ctx, session.UserID, domain.MyActivitiesFilter{
		Scope:  scope,
		Limit:  limit,
		Offset: offset,
	})
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(newActivitiesPageOutput(page), http.StatusOK)
}
