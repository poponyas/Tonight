package auth_transport

type StartRegistrationInput struct {
	Email    string `json:"email"`
	Password string `json:"password"`
}

type UserCodeInput struct {
	RegistrationToken string `json:"registration_token"`
	Code              string `json:"code"`
}

type CompleteRegistrationInput struct {
	RegistrationToken string  `json:"registration_token"`
	DisplayName       string  `json:"display_name"`
	CityID            int64   `json:"city_id"`
	Bio               *string `json:"bio"`
	InterestIDs       []int64 `json:"interest_ids"`
}

type LoginInput struct {
	Email    string `json:"email"`
	Password string `json:"password"`
}

type ResendCodeInput struct {
	RegistrationToken string `json:"registration_token"`
}

type RefreshTokenInput struct {
	RefreshToken string `json:"refresh_token"`
}
