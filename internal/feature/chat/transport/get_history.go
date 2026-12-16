package activity_chat_transport

import (
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func (t *HTTPActivityChatTransport) GetHistory(rw http.ResponseWriter, r *http.Request) {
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

	beforeID, err := core_frompath.GetQueriesInt64(r, "before_id")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	limit, err := core_frompath.GetQueriesInt32(r, "limit")
	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	var beforeIDValue int64
	if beforeID != nil {
		beforeIDValue = *beforeID
	}
	var limitValue int32
	if limit != nil {
		limitValue = *limit
	}

	response, err := t.activityChatService.GetHistory(
		ctx,
		activityID,
		session.UserID,
		beforeIDValue,
		limitValue,
	)

	if err != nil {
		responseHandler.ErrorResponse(err)
		return
	}

	responseHandler.JSONResponse(
		newGetHistoryOutput(response),
		http.StatusOK,
	)
}
