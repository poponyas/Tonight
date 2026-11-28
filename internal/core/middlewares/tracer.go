package core_middlewares

import (
	"net/http"
	"time"

	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	"go.uber.org/zap"
)

func Tracer(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		startedAt := time.Now()
		writer := wrapResponseWriter(w)
		log := core_logger.FromContext(r.Context()).With(
			zap.String("method", r.Method),
			zap.String("path", r.URL.Path),
		)
		ctx := core_logger.ToContext(r.Context(), log)

		defer func() {
			fields := []zap.Field{
				zap.Int("status", writer.status()),
				zap.Duration("duration", time.Since(startedAt)),
				zap.Int("response_bytes", writer.bytesWritten),
				zap.Bool("aborted", writer.aborted),
				zap.Bool("hijacked", writer.hijacked),
			}
			switch {
			case writer.status() >= 500 || writer.aborted:
				log.Error("HTTP request completed", fields...)
			case writer.status() >= 400:
				log.Warn("HTTP request completed", fields...)
			default:
				log.Info("HTTP request completed", fields...)
			}
		}()

		next.ServeHTTP(writer, r.WithContext(ctx))
	})
}
