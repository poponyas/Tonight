package activities_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivitiesTransport) MyStatistics(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	responseHandler := core_response.NewResponseHandler(rw, core_logger.FromContext(ctx))
	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}
	year, err := core_frompath.GetQueriesInt64(r, "year")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	month, err := core_frompath.GetQueriesInt64(r, "month")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	if year == nil || month == nil {
		responseHandler.ErrorResponse(core_errors.ErrInvalidRequest)
		return
	}
	input := MyStatisticsInput{Year: *year, Month: *month}
	statistics, err := t.activitiesService.MyStatistics(ctx, session.UserID, input.Year, input.Month)
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	responseHandler.JSONResponse(newMyStatisticsOutput(statistics), http.StatusOK)
}
