package core_middlewares

import (
	"bufio"
	"net"
	"net/http"
)

type responseWriter struct {
	http.ResponseWriter
	statusCode   int
	bytesWritten int
	hijacked     bool
	aborted      bool
}

func wrapResponseWriter(w http.ResponseWriter) *responseWriter {
	if writer, ok := w.(*responseWriter); ok {
		return writer
	}
	return &responseWriter{ResponseWriter: w}
}

func (w *responseWriter) WriteHeader(statusCode int) {
	if w.statusCode != 0 || w.hijacked {
		return
	}
	w.ResponseWriter.WriteHeader(statusCode)
	if statusCode >= 200 || statusCode == http.StatusSwitchingProtocols {
		w.statusCode = statusCode
	}
}

func (w *responseWriter) Write(body []byte) (int, error) {
	if w.statusCode == 0 && !w.hijacked {
		w.WriteHeader(http.StatusOK)
	}
	n, err := w.ResponseWriter.Write(body)
	w.bytesWritten += n
	return n, err
}

func (w *responseWriter) Unwrap() http.ResponseWriter {
	return w.ResponseWriter
}

func (w *responseWriter) FlushError() error {
	if w.statusCode == 0 {
		w.WriteHeader(http.StatusOK)
	}
	return http.NewResponseController(w.ResponseWriter).Flush()
}

func (w *responseWriter) Flush() {
	_ = w.FlushError()
}

func (w *responseWriter) Hijack() (net.Conn, *bufio.ReadWriter, error) {
	conn, buffer, err := http.NewResponseController(w.ResponseWriter).Hijack()
	if err == nil {
		w.hijacked = true
	}
	return conn, buffer, err
}

func (w *responseWriter) status() int {
	if w.statusCode == 0 && !w.hijacked {
		return http.StatusOK
	}
	return w.statusCode
}
