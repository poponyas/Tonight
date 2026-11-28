package core_email

import (
	"context"
	"fmt"
	"time"

	"github.com/wneessen/go-mail"
)

type Sender struct {
	client *mail.Client
	from   string
}

func NewSender(config Config) (*Sender, error) {
	client, err := mail.NewClient(
		config.Host,
		mail.WithPort(config.Port),
		mail.WithUsername(config.Username),
		mail.WithPassword(config.Password),
		mail.WithSMTPAuth(mail.SMTPAuthPlain),
		mail.WithSSL(),
		mail.WithTimeout(10*time.Second),
	)
	if err != nil {
		return nil, fmt.Errorf("create SMTP client: %w", err)
	}

	return &Sender{
		client: client,
		from:   config.From,
	}, nil
}

func (s *Sender) SendRegistrationCode(
	ctx context.Context,
	email string,
	code string,
) error {
	message := mail.NewMsg()

	if err := message.From(s.from); err != nil {
		return fmt.Errorf("set sender: %w", err)
	}

	if err := message.To(email); err != nil {
		return fmt.Errorf("set recipient: %w", err)
	}

	message.Subject("Tonight — подтверждение почты")
	message.SetBodyString(
		mail.TypeTextPlain,
		fmt.Sprintf(
			"Ваш код подтверждения: %s\nКод действует 10 минут.",
			code,
		),
	)

	if err := s.client.DialAndSendWithContext(ctx, message); err != nil {
		return fmt.Errorf("send registration code: %w", err)
	}

	return nil
}
