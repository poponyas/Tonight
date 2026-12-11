package activities_transport

import (
	"context"
	"net/http"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_frompath "github.com/poponyas/Tonight/internal/core/from_path"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

type recommendationService interface {
	GetRecommendations(context.Context, uuid.UUID, *int) ([]domain.RecommendedActivity, error)
}

type recommendedActivityOutput struct {
	ActivityListItemOutput
	MatchedInterestCount int32 `json:"matched_interest_count"`
}

func RecommendationsHandler(service recommendationService) http.HandlerFunc {
	return func(rw http.ResponseWriter, r *http.Request) {
		ctx := r.Context()
		response := core_response.NewResponseHandler(rw, core_logger.FromContext(ctx))
		session, ok := core_middlewares.AuthFromContext(ctx)
		if !ok {
			response.ErrorResponse(core_errors.ErrUnauthorized)
			return
		}

		limit, err := core_frompath.GetQueriesInt(r, "limit")
		if err != nil {
			response.ErrorResponse(err)
			return
		}

		items, err := service.GetRecommendations(ctx, session.UserID, limit)
		if err != nil {
			response.ErrorResponse(err)
			return
		}

		output := make([]recommendedActivityOutput, len(items))
		for i, item := range items {
			output[i] = recommendedActivityOutput{
				ActivityListItemOutput: newActivityListItemOutput(item.ActivityListItem),
				MatchedInterestCount:   item.MatchedInterestCount,
			}
		}
		response.JSONResponse(struct {
			Items []recommendedActivityOutput `json:"items"`
		}{Items: output}, http.StatusOK)
	}
}
