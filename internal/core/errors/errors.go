package core_errors

import "errors"

var (
	ErrInvalidRequest              = errors.New("invalid request")
	ErrInvalidEmail                = errors.New("invalid email")
	ErrInvalidCity                 = errors.New("selected city does not exist")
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
