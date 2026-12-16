package activities_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivitiesTransport) GetFutureActivities(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}

	cityID, err := core_frompath.GetQueriesInt64(r, "city_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	timeFrom, err := core_frompath.GetQueriesTime(r, "time_from")
	if err != nil {
		responseHandler.DecodeError(err)
		return
	}
	if cityID == nil || timeFrom == nil {
		responseHandler.ErrorResponse(core_errors.ErrInvalidRequest)
		return
	}
	timeTo, err := core_frompath.GetQueriesTime(r, "time_to")
	if err != nil {
		responseHandler.DecodeError(err)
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
	input := GetFutureActivitiesInput{
		CityID:   *cityID,
		TimeFrom: *timeFrom,
		TimeTo:   timeTo,
		Limit:    limit,
		Offset:   offset,
	}
	page, err := t.activitiesService.GetFutureActivities(ctx, session.UserID, input.toDomain())
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	responseHandler.JSONResponse(newActivitiesPageOutput(page), http.StatusOK)
}
