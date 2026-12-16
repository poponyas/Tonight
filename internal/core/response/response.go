package core_response

import (
	"encoding/json/v2"
	"errors"
	"net/http"

	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	"go.uber.org/zap"
)

type ErrMessage struct {
	Error   string `json:"error"`
	Message string `json:"message"`
}

type ResponseHandler struct {
	http.ResponseWriter

	log *core_logger.Logger
}

func NewResponseHandler(
	rw http.ResponseWriter,
	log *core_logger.Logger,
) *ResponseHandler {
	return &ResponseHandler{
		ResponseWriter: rw,
		log:            log,
	}
}

func (rw *ResponseHandler) JSONResponse(body any, statusCode int) {
	data, err := json.Marshal(body)
	if err != nil {
		rw.logError("encode JSON response", err)
		statusCode = http.StatusInternalServerError
		data = []byte(`{"error":"internal_error","message":"Internal server error"}`)
	}

	rw.Header().Set("Content-Type", "application/json")
	rw.WriteHeader(statusCode)
	if _, err := rw.Write(data); err != nil {
		rw.logError("write JSON response", err)
	}
}

func (rw *ResponseHandler) ErrorResponse(err error) {
	statusCode := http.StatusInternalServerError
	body := ErrMessage{Error: "internal_error", Message: "Internal server error"}
	var maxBytesError *http.MaxBytesError

	switch {
	case errors.Is(err, core_errors.ErrForbidden):
		statusCode = http.StatusForbidden
		body = ErrMessage{Error: "forbidden", Message: core_errors.ErrForbidden.Error()}
	case errors.Is(err, core_errors.ErrChatForbidden):
		statusCode = http.StatusForbidden
		body = ErrMessage{Error: "chat_forbidden", Message: core_errors.ErrChatForbidden.Error()}
	case errors.Is(err, core_errors.ErrInvalidPasswordReset):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_password_reset", Message: core_errors.ErrInvalidPasswordReset.Error()}
	case errors.Is(err, core_errors.ErrServiceUnavailable):
		statusCode = http.StatusServiceUnavailable
		body = ErrMessage{Error: "service_unavailable", Message: core_errors.ErrServiceUnavailable.Error()}
	case errors.Is(err, core_errors.ErrInvalidPathValue):
		statusCode = http.StatusBadRequest
		body = ErrMessage{Error: "invalid_path_value", Message: core_errors.ErrInvalidPathValue.Error()}
	case errors.Is(err, core_errors.ErrProfileNotFound):
		statusCode = http.StatusNotFound
		body = ErrMessage{Error: "profile_not_found", Message: core_errors.ErrProfileNotFound.Error()}
	case errors.Is(err, core_errors.ErrActivityNotFound):
		statusCode = http.StatusNotFound
		body = ErrMessage{Error: "activity_not_found", Message: core_errors.ErrActivityNotFound.Error()}
	case errors.Is(err, core_errors.ErrActivityForbidden):
		statusCode = http.StatusForbidden
		body = ErrMessage{Error: "activity_forbidden", Message: core_errors.ErrActivityForbidden.Error()}
	case errors.Is(err, core_errors.ErrActivityHasParticipants):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "activity_has_participants", Message: core_errors.ErrActivityHasParticipants.Error()}
	case errors.Is(err, core_errors.ErrActivityCancelled):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "activity_cancelled", Message: core_errors.ErrActivityCancelled.Error()}
	case errors.Is(err, core_errors.ErrActivityStarted):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "activity_started", Message: core_errors.ErrActivityStarted.Error()}
	case errors.Is(err, core_errors.ErrOrganizerCannotLeave):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "organizer_cannot_leave", Message: core_errors.ErrOrganizerCannotLeave.Error()}
	case errors.Is(err, core_errors.ErrAlreadyRegistered):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "already_registered", Message: core_errors.ErrAlreadyRegistered.Error()}
	case errors.Is(err, core_errors.ErrWaitlistRequired):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "waitlist_required", Message: core_errors.ErrWaitlistRequired.Error()}
	case errors.Is(err, core_errors.ErrAvatarTooLarge):
		statusCode = http.StatusRequestEntityTooLarge
		body = ErrMessage{Error: "avatar_too_large", Message: core_errors.ErrAvatarTooLarge.Error()}
	case errors.Is(err, core_errors.ErrUnsupportedImageType):
		statusCode = http.StatusUnsupportedMediaType
		body = ErrMessage{Error: "unsupported_image_type", Message: core_errors.ErrUnsupportedImageType.Error()}
	case errors.As(err, &maxBytesError):
		statusCode = http.StatusRequestEntityTooLarge
		body = ErrMessage{Error: "body_too_large", Message: "Request body is too large"}
	case errors.Is(err, core_errors.ErrInvalidRequest):
		statusCode = http.StatusBadRequest
		body = ErrMessage{Error: "invalid_request", Message: "Invalid request body"}
	case errors.Is(err, core_errors.ErrTitleInvalid):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_title", Message: core_errors.ErrTitleInvalid.Error()}
	case errors.Is(err, core_errors.ErrDescriptionInvalid):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_description", Message: core_errors.ErrDescriptionInvalid.Error()}
	case errors.Is(err, core_errors.ErrLocationTextInvalid):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_location_text", Message: core_errors.ErrLocationTextInvalid.Error()}
	case errors.Is(err, core_errors.ErrCapacityInvalid):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_capacity", Message: core_errors.ErrCapacityInvalid.Error()}
	case errors.Is(err, core_errors.ErrStartsAtInvalid):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_starts_at", Message: core_errors.ErrStartsAtInvalid.Error()}
	case errors.Is(err, core_errors.ErrEndsAtInvalid):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_ends_at", Message: core_errors.ErrEndsAtInvalid.Error()}
	case errors.Is(err, core_errors.ErrInvalidCategory):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_category", Message: core_errors.ErrInvalidCategory.Error()}
	case errors.Is(err, core_errors.ErrActiveOrganizedActivity):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "active_organized_activity", Message: core_errors.ErrActiveOrganizedActivity.Error()}
	case errors.Is(err, core_errors.ErrScheduleConflict):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "schedule_conflict", Message: core_errors.ErrScheduleConflict.Error()}
	case errors.Is(err, core_errors.ErrInvalidEmail):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_email", Message: core_errors.ErrInvalidEmail.Error()}
	case errors.Is(err, core_errors.ErrInvalidName):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_name", Message: core_errors.ErrInvalidName.Error()}
	case errors.Is(err, core_errors.ErrInvalidBio):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_bio", Message: core_errors.ErrInvalidBio.Error()}
	case errors.Is(err, core_errors.ErrInvalidCity):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_city", Message: core_errors.ErrInvalidCity.Error()}
	case errors.Is(err, core_errors.ErrInvalidInterests):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_interests", Message: core_errors.ErrInvalidInterests.Error()}
	case errors.Is(err, core_errors.ErrInvalidPassword):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_password", Message: core_errors.ErrInvalidPassword.Error()}
	case errors.Is(err, core_errors.ErrUnauthorized):
		statusCode = http.StatusUnauthorized
		rw.Header().Set("WWW-Authenticate", "Bearer")
		body = ErrMessage{Error: "unauthorized", Message: core_errors.ErrUnauthorized.Error()}
	case errors.Is(err, core_errors.ErrInvalidCredentials):
		statusCode = http.StatusUnauthorized
		body = ErrMessage{Error: "invalid_credentials", Message: core_errors.ErrInvalidCredentials.Error()}
	case errors.Is(err, core_errors.ErrEmailExists):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "email_exists", Message: core_errors.ErrEmailExists.Error()}
	case errors.Is(err, core_errors.ErrCodeSendTooSoon):
		statusCode = http.StatusTooManyRequests
		body = ErrMessage{Error: "code_send_too_soon", Message: core_errors.ErrCodeSendTooSoon.Error()}
	case errors.Is(err, core_errors.ErrRegistrationNotFound):
		statusCode = http.StatusNotFound
		body = ErrMessage{Error: "registration_not_found", Message: core_errors.ErrRegistrationNotFound.Error()}
	case errors.Is(err, core_errors.ErrInvalidCode):
		statusCode = http.StatusUnprocessableEntity
		body = ErrMessage{Error: "invalid_code", Message: core_errors.ErrInvalidCode.Error()}
	case errors.Is(err, core_errors.ErrCodeExpired):
		statusCode = http.StatusGone
		body = ErrMessage{Error: "code_expired", Message: core_errors.ErrCodeExpired.Error()}
	case errors.Is(err, core_errors.ErrRegistrationExpired):
		statusCode = http.StatusGone
		body = ErrMessage{Error: "registration_expired", Message: core_errors.ErrRegistrationExpired.Error()}
	case errors.Is(err, core_errors.ErrCodeAttemptsExceeded):
		statusCode = http.StatusTooManyRequests
		body = ErrMessage{Error: "code_attempts_exceeded", Message: core_errors.ErrCodeAttemptsExceeded.Error()}
	case errors.Is(err, core_errors.ErrRegistrationAlreadyVerified):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "registration_already_verified", Message: core_errors.ErrRegistrationAlreadyVerified.Error()}
	case errors.Is(err, core_errors.ErrRegistrationCompleted):
		statusCode = http.StatusConflict
		body = ErrMessage{Error: "registration_completed", Message: core_errors.ErrRegistrationCompleted.Error()}
	default:
		rw.logError("handle HTTP request", err)
	}

	rw.JSONResponse(body, statusCode)
}

func (rw *ResponseHandler) logError(message string, err error) {
	if rw.log != nil {
		rw.log.Error(message, zap.Error(err))
	}
}

func (rw *ResponseHandler) DecodeError(err error) {
	rw.ErrorResponse(errors.Join(core_errors.ErrInvalidRequest, err))
}

func (rw *ResponseHandler) NoContent() {
	rw.WriteHeader(http.StatusNoContent)
}
