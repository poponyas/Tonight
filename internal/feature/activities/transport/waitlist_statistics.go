package activities_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivitiesTransport) WaitlistStatistics(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	responseHandler := core_response.NewResponseHandler(rw, core_logger.FromContext(ctx))
	dateFrom, err := core_frompath.GetQueriesDate(r, "date_from")
	if err != nil {
		responseHandler.DecodeError(err)
		return
	}
	dateTo, err := core_frompath.GetQueriesDate(r, "date_to")
	if err != nil {
		responseHandler.DecodeError(err)
		return
	}
	if dateFrom == nil || dateTo == nil {
		responseHandler.ErrorResponse(core_errors.ErrInvalidRequest)
		return
	}
	cityID, err := core_frompath.GetQueriesInt64(r, "city_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	input := WaitlistStatisticsInput{DateFrom: *dateFrom, DateTo: *dateTo, CityID: cityID}
	statistics, err := t.activitiesService.WaitlistStatistics(ctx, input.toDomain())
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	responseHandler.JSONResponse(newWaitlistStatisticsResponse(statistics), http.StatusOK)
}
