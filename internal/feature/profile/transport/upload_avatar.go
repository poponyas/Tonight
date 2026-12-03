package profile_transport

import (
	"fmt"
	"io"
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_response "github.com/poponyas/Tonight/internal/core/response"
	profile_service "github.com/poponyas/Tonight/internal/feature/profile/service"
)

const maxAvatarRequestSize = profile_service.MaxAvatarSize + (1 << 20)

func (t *HTTPProfileTransport) UploadAvatar(rw http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	log := core_logger.FromContext(ctx)
	responseHandler := core_response.NewResponseHandler(rw, log)

	session, ok := core_middlewares.AuthFromContext(ctx)
	if !ok {
		responseHandler.ErrorResponse(core_errors.ErrUnauthorized)
		return
	}
	r.Body = http.MaxBytesReader(rw, r.Body, maxAvatarRequestSize)
	defer r.Body.Close()
	defer func() {
		if r.MultipartForm != nil {
			_ = r.MultipartForm.RemoveAll()
		}
	}()
	if err := r.ParseMultipartForm(1 << 20); err != nil {
		responseHandler.DecodeError(err)
		return
	}
	if len(r.MultipartForm.File) != 1 || len(r.MultipartForm.File["file"]) != 1 || len(r.MultipartForm.Value) != 0 {
		responseHandler.ErrorResponse(core_errors.ErrInvalidRequest)
		return
	}
	file, header, err := r.FormFile("file")
	if err != nil {
		responseHandler.DecodeError(err)
		return
	}
	defer file.Close()

	sniffBuf := make([]byte, 512)
	n, err := io.ReadFull(file, sniffBuf)
	if err != nil && err != io.EOF && err != io.ErrUnexpectedEOF {
		responseHandler.ErrorResponse(fmt.Errorf("read avatar: %w", err))
		return
	}
	detectedType := http.DetectContentType(sniffBuf[:n])
	if _, err := file.Seek(0, io.SeekStart); err != nil {
		responseHandler.ErrorResponse(fmt.Errorf("reset avatar reader: %w", err))
		return
	}
	if err := t.profileService.UploadAvatar(ctx, session.UserID, file, header.Size, detectedType); err != nil {
		responseHandler.ErrorResponse(err)
		return
	}
	responseHandler.NoContent()
}
