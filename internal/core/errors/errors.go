package core_errors

import "errors"

var (
	ErrInvalidRequest              = errors.New("invalid request")
	ErrAvatarTooLarge              = errors.New("avatar must not exceed 5 MiB")
	ErrUnsupportedImageType        = errors.New("only JPEG and PNG avatars are supported")
	ErrTransactionOutcomeUnknown   = errors.New("transaction commit outcome is unknown")
	ErrInvalidEmail                = errors.New("invalid email")
	ErrInvalidName                 = errors.New("display name must contain between 1 and 80 characters")
	ErrInvalidBio                  = errors.New("bio must not exceed 500 characters")
	ErrInvalidCity                 = errors.New("selected city does not exist")
	ErrInvalidInterests            = errors.New("selected interests do not exist or are unavailable")
	ErrInvalidPassword             = errors.New("password must contain at least 8 characters")
	ErrInvalidCredentials          = errors.New("Invalid email or password")
	ErrUnauthorized                = errors.New("Authentication required")
	ErrEmailExists                 = errors.New("user with this email already exists")
	ErrNoRows                      = errors.New("no rows")
	ErrCodeSendTooSoon             = errors.New("registration code can only be sent once every 60 seconds")
	ErrCodeAttemptsExceeded        = errors.New("code attempts exceeded")
	ErrInvalidCode                 = errors.New("invalid verification code")
	ErrCodeExpired                 = errors.New("verification code has expired")
	ErrRegistrationExpired         = errors.New("registration has expired")
	ErrRegistrationNotFound        = errors.New("registration attempt not found")
	ErrRegistrationAlreadyVerified = errors.New("registration email is already verified")
	ErrRegistrationCompleted       = errors.New("registration is already completed")
)
