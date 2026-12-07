package activities_transport

import (
	"net/http"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivitiesTransport) GetActivities(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	cityID, err := core_frompath.GetQueriesInt64(r, "city_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	categoryID, err := core_frompath.GetQueriesInt64(r, "category_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	interestID, err := core_frompath.GetQueriesInt64(r, "interest_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	search, err := core_frompath.GetQueriesString(r, "search")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	sort, err := core_frompath.GetQueriesString(r, "sort")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	startsFrom, err := core_frompath.GetQueriesTime(r, "starts_from")
	if err != nil {
		responseHandler.DecodeError(err)
		return
	}

	startsTo, err := core_frompath.GetQueriesTime(r, "starts_to")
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
	page, err := t.activitiesService.GetActivities(ctx, domain.ActivitiesFilter{
		CityID:     cityID,
		CategoryID: categoryID,
		InterestID: interestID,
		Search:     search,
		Sort:       sort,
		StartsFrom: startsFrom,
		StartsTo:   startsTo,
		Limit:      limit,
		Offset:     offset,
	})
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(newActivitiesPageOutput(page), http.StatusOK)
}
