package core_email

import (
	"fmt"

	"github.com/kelseyhightower/envconfig"
)

type Config struct {
	Host     string `envconfig:"HOST" required:"true"`
	Port     int    `envconfig:"PORT" default:"465"`
	TLSMode  string `envconfig:"TLS_MODE" default:"ssl"`
	Username string `envconfig:"USER" required:"true"`
	Password string `envconfig:"PASSWORD" required:"true"`
	From     string `envconfig:"FROM" required:"true"`
}

func NewConfig() (Config, error) {
	var cfg Config

	if err := envconfig.Process("SMTP", &cfg); err != nil {
		return Config{}, fmt.Errorf("load SMTP config: %w", err)
	}

	if err := cfg.validate(); err != nil {
		return Config{}, err
	}

	return cfg, nil
}

func (c Config) validate() error {
	if c.Port < 1 || c.Port > 65535 {
		return fmt.Errorf("SMTP port must be between 1 and 65535")
	}
	switch c.TLSMode {
	case "", "ssl", "starttls":
	default:
		return fmt.Errorf("SMTP_TLS_MODE must be ssl or starttls")
	}
	return nil
}

func NewConfigMust() Config {
	config, err := NewConfig()
	if err != nil {
		panic(fmt.Errorf("init config: %w", err))
	}

	return config
}
