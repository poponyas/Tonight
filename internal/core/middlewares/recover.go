package core_middlewares

import (
	"net/http"
	"runtime/debug"

	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_response "github.com/poponyas/Tonight/internal/core/response"
	"go.uber.org/zap"
)

func Recover(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		writer := wrapResponseWriter(w)
		defer func() {
			recovered := recover()
			if recovered == nil {
				return
			}
			if recovered == http.ErrAbortHandler {
				writer.aborted = true
				panic(http.ErrAbortHandler)
			}

			log := core_logger.FromContext(r.Context())
			log.Error("HTTP request panic", zap.Any("panic", recovered), zap.ByteString("stack", debug.Stack()))
			if writer.statusCode != 0 || writer.hijacked {
				writer.aborted = true
				panic(http.ErrAbortHandler)
			}

			core_response.NewResponseHandler(writer, log).JSONResponse(core_response.ErrMessage{
				Error:   "internal_error",
				Message: "Internal server error",
			}, http.StatusInternalServerError)
		}()
		next.ServeHTTP(writer, r)
	})
}
