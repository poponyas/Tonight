package catalog_transport

import (
	"fmt"
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPTransportCatalog) GetInterests(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	categoryID, err := core_frompath.GetQueriesInt64(r, "category_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	if categoryID == nil {
		responseHandler.ErrorResponse(fmt.Errorf("category_id is required: %w", core_errors.ErrInvalidRequest))
		return
	}

	result, err := t.catalogService.GetInterests(ctx, *categoryID)
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(interestDomainsToResponses(result), http.StatusOK)
}
