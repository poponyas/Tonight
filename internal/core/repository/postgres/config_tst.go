package core_postgres_pool

import (
	"fmt"
	"time"

	"github.com/kelseyhightower/envconfig"
)

type ConfigTest struct {
	Host             string        `envconfig:"TEST_POSTGRES_HOST" default:"127.0.0.1"`
	Port             uint16        `envconfig:"TEST_POSTGRES_PORT" default:"5434"`
	User             string        `envconfig:"TEST_POSTGRES_USER" required:"true"`
	Password         string        `envconfig:"TEST_POSTGRES_PASSWORD" required:"true"`
	Database         string        `envconfig:"TEST_POSTGRES_DB" required:"true"`
	SSLMode          string        `envconfig:"TEST_POSTGRES_SSLMODE" default:"disable"`
	OperationTimeout time.Duration `envconfig:"TEST_DATABASE_TIMEOUT" default:"30s"`
}

func NewConfigTest() (Config, error) {
	var configTest ConfigTest
	if err := envconfig.Process("", &configTest); err != nil {
		return Config{}, fmt.Errorf("load postgres config: %w", err)
	}

	config := Config{
		Host:             configTest.Host,
		Port:             configTest.Port,
		User:             configTest.User,
		Password:         configTest.Password,
		Database:         configTest.Database,
		SSLMode:          configTest.SSLMode,
		OperationTimeout: configTest.OperationTimeout,
	}
	if err := config.validate(); err != nil {
		return Config{}, err
	}
	return config, nil
}

func NewConfigMustTest() Config {
	config, err := NewConfigTest()
	if err != nil {
		panic(fmt.Errorf("init pgxpool config: %w", err))
	}
	return config
}
