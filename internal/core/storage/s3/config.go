package core_s3

import (
	"fmt"
	"net/url"
	"strings"
	"time"

	"github.com/kelseyhightower/envconfig"
)

type Config struct {
	Endpoint        string        `envconfig:"ENDPOINT" required:"true"`
	PublicEndpoint  string        `envconfig:"PUBLIC_ENDPOINT"`
	Region          string        `envconfig:"REGION" default:"us-east-1"`
	Bucket          string        `envconfig:"BUCKET" default:"tonight-avatars"`
	AccessKeyID     string        `envconfig:"ACCESS_KEY_ID" required:"true"`
	SecretAccessKey string        `envconfig:"SECRET_ACCESS_KEY" required:"true"`
	UsePathStyle    bool          `envconfig:"USE_PATH_STYLE" default:"true"`
	OpTimeout       time.Duration `envconfig:"OP_TIMEOUT" default:"10s"`
	PresignTTL      time.Duration `envconfig:"PRESIGN_TTL" default:"15m"`
}

func NewConfig() (Config, error) {
	var cfg Config
	if err := envconfig.Process("S3", &cfg); err != nil {
		return Config{}, fmt.Errorf("load S3 config: %w", err)
	}

	cfg.Endpoint = strings.TrimSpace(cfg.Endpoint)
	cfg.PublicEndpoint = strings.TrimSpace(cfg.PublicEndpoint)
	cfg.Region = strings.TrimSpace(cfg.Region)
	cfg.Bucket = strings.TrimSpace(cfg.Bucket)
	cfg.AccessKeyID = strings.TrimSpace(cfg.AccessKeyID)

	if err := cfg.validate(); err != nil {
		return Config{}, err
	}

	return cfg, nil
}

func (c Config) validate() error {
	for name, value := range map[string]string{
		"S3_ENDPOINT":        c.Endpoint,
		"S3_PUBLIC_ENDPOINT": c.PublicEndpoint,
	} {
		if name == "S3_PUBLIC_ENDPOINT" && value == "" {
			continue
		}
		endpoint, err := url.Parse(value)
		if err != nil || endpoint.Hostname() == "" || (endpoint.Scheme != "http" && endpoint.Scheme != "https") {
			return fmt.Errorf("%s must be an absolute HTTP or HTTPS URL", name)
		}
		if endpoint.User != nil || endpoint.RawQuery != "" || endpoint.ForceQuery || endpoint.Fragment != "" || (endpoint.Path != "" && endpoint.Path != "/") {
			return fmt.Errorf("%s must not contain credentials, a path, query parameters or a fragment", name)
		}
	}
	if strings.TrimSpace(c.Region) == "" {
		return fmt.Errorf("S3_REGION must not be empty")
	}
	if strings.TrimSpace(c.Bucket) == "" {
		return fmt.Errorf("S3_BUCKET must not be empty")
	}
	if strings.TrimSpace(c.AccessKeyID) == "" {
		return fmt.Errorf("S3_ACCESS_KEY_ID must not be empty")
	}
	if strings.TrimSpace(c.SecretAccessKey) == "" {
		return fmt.Errorf("S3_SECRET_ACCESS_KEY must not be empty")
	}
	if c.OpTimeout <= 0 {
		return fmt.Errorf("S3_OP_TIMEOUT must be positive")
	}
	if c.PresignTTL < time.Second || c.PresignTTL > 7*24*time.Hour {
		return fmt.Errorf("S3_PRESIGN_TTL must be between 1 second and 7 days")
	}

	return nil
}

func NewConfigMust() Config {
	cfg, err := NewConfig()
	if err != nil {
		panic(fmt.Errorf("init S3 config: %w", err))
	}

	return cfg
}
