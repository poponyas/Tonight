package catalog_transport

import (
	"net/http"

	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPTransportCatalog) GetCities(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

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

	search := r.URL.Query().Get("search")

	result, err := t.catalogService.GetCities(ctx, search, limit, offset)
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(cityDomainsToResponses(result), http.StatusOK)
}
