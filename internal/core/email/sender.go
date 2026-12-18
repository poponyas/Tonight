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
	if err := config.validate(); err != nil {
		return nil, err
	}
	options := []mail.Option{
		mail.WithPort(config.Port),
		mail.WithUsername(config.Username),
		mail.WithPassword(config.Password),
		mail.WithSMTPAuth(mail.SMTPAuthPlain),
		mail.WithTLSPolicy(mail.TLSMandatory),
		mail.WithTimeout(10 * time.Second),
	}
	if config.TLSMode == "" || config.TLSMode == "ssl" {
		options = append(options, mail.WithSSL())
	}
	client, err := mail.NewClient(config.Host, options...)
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
	return s.sendCode(ctx, email, "Tonight — подтверждение почты",
		fmt.Sprintf("Ваш код подтверждения: %s\nКод действует 10 минут.", code))
}

func (s *Sender) SendPasswordResetCode(ctx context.Context, email, code string) error {
	return s.sendCode(ctx, email, "Tonight — восстановление пароля",
		fmt.Sprintf("Ваш код восстановления пароля: %s\nКод действует 10 минут.\nЕсли вы не запрашивали смену пароля, проигнорируйте это письмо.", code))
}

func (s *Sender) sendCode(ctx context.Context, email, subject, body string) error {
	message := mail.NewMsg()

	if err := message.From(s.from); err != nil {
		return fmt.Errorf("set sender: %w", err)
	}

	if err := message.To(email); err != nil {
		return fmt.Errorf("set recipient: %w", err)
	}

	message.Subject(subject)
	message.SetBodyString(mail.TypeTextPlain, body)

	if err := s.client.DialAndSendWithContext(ctx, message); err != nil {
		return fmt.Errorf("send code email: %w", err)
	}

	return nil
}
