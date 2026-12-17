package core_postgres_pool

import (
	"fmt"
	"strings"
	"time"

	"github.com/kelseyhightower/envconfig"
)

type Config struct {
	Host             string        `envconfig:"POSTGRES_HOST" default:"127.0.0.1"`
	Port             uint16        `envconfig:"POSTGRES_PORT" default:"5433"`
	User             string        `envconfig:"APP_POSTGRES_USER" required:"true"`
	Password         string        `envconfig:"APP_POSTGRES_PASSWORD" required:"true"`
	Database         string        `envconfig:"POSTGRES_DB" required:"true"`
	SSLMode          string        `envconfig:"POSTGRES_SSLMODE" default:"disable"`
	OperationTimeout time.Duration `envconfig:"DATABASE_TIMEOUT" default:"30s"`
}

func NewConfig() (Config, error) {
	var config Config
	if err := envconfig.Process("", &config); err != nil {
		return Config{}, fmt.Errorf("load postgres config: %w", err)
	}
	if err := config.validate(); err != nil {
		return Config{}, err
	}
	return config, nil
}

func (c Config) validate() error {
	if strings.TrimSpace(c.Host) == "" {
		return fmt.Errorf("POSTGRES_HOST must not be empty")
	}
	if c.Port == 0 {
		return fmt.Errorf("POSTGRES_PORT must be between 1 and 65535")
	}
	if strings.TrimSpace(c.User) == "" {
		return fmt.Errorf("APP_POSTGRES_USER must not be empty")
	}
	if c.Password == "" {
		return fmt.Errorf("APP_POSTGRES_PASSWORD must not be empty")
	}
	if strings.TrimSpace(c.Database) == "" {
		return fmt.Errorf("POSTGRES_DB must not be empty")
	}
	switch c.SSLMode {
	case "disable", "allow", "prefer", "require", "verify-ca", "verify-full":
	default:
		return fmt.Errorf("POSTGRES_SSLMODE must be disable, allow, prefer, require, verify-ca or verify-full")
	}
	if c.OperationTimeout <= 0 {
		return fmt.Errorf("DATABASE_TIMEOUT must be positive")
	}
	return nil
}

func NewConfigMust() Config {
	config, err := NewConfig()
	if err != nil {
		panic(fmt.Errorf("init pgxpool config: %w", err))
	}
	return config
}
