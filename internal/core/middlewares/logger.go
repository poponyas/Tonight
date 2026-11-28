package core_middlewares

import (
	"net/http"

	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	"go.uber.org/zap"
)

func Logger(log *core_logger.Logger) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			requestLogger := log.With(zap.String("request_id", RequestIDFromContext(r.Context())))
			ctx := core_logger.ToContext(r.Context(), requestLogger)
			next.ServeHTTP(w, r.WithContext(ctx))
		})
	}
}
