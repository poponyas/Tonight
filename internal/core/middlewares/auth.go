package core_middlewares

import (
	"context"
	"net/http"
	"strings"

	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
)

type authSessionKey struct{}

type Authenticator interface {
	Authenticate(ctx context.Context, accessToken string) (domain.AuthSession, error)
}

func AuthFromContext(ctx context.Context) (domain.AuthSession, bool) {
	session, ok := ctx.Value(authSessionKey{}).(domain.AuthSession)
	return session, ok
}

func Auth(authenticator Authenticator) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			response := core_response.NewResponseHandler(w, core_logger.FromContext(r.Context()))
			headers := r.Header.Values("Authorization")
			if len(headers) != 1 {
				response.ErrorResponse(core_errors.ErrUnauthorized)
				return
			}
			parts := strings.Fields(headers[0])
			if len(parts) != 2 || !strings.EqualFold(parts[0], "Bearer") {
				response.ErrorResponse(core_errors.ErrUnauthorized)
				return
			}
			session, err := authenticator.Authenticate(r.Context(), parts[1])
			if err != nil {
				response.ErrorResponse(err)
				return
			}
			ctx := context.WithValue(r.Context(), authSessionKey{}, session)
			next.ServeHTTP(w, r.WithContext(ctx))
		})
	}
}
