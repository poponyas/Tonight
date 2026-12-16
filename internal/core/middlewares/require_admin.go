package core_middlewares

import (
	"net/http"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

func RequireAdmin(next http.Handler) http.Handler {
	return http.HandlerFunc(func(rw http.ResponseWriter, r *http.Request) {
		response := core_response.NewResponseHandler(rw, core_logger.FromContext(r.Context()))
		session, ok := AuthFromContext(r.Context())
		if !ok {
			response.ErrorResponse(core_errors.ErrUnauthorized)
			return
		}
		if session.Role != domain.UserRoleAdmin {
			response.ErrorResponse(core_errors.ErrForbidden)
			return
		}
		next.ServeHTTP(rw, r)
	})
}
