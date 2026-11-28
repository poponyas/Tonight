package core_token

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"fmt"
	"time"

	"github.com/golang-jwt/jwt/v5"
	"github.com/google/uuid"
	"github.com/kelseyhightower/envconfig"
)

type JWTConfig struct {
	Secret    string        `envconfig:"SECRET" required:"true"`
	AccessTTL time.Duration `envconfig:"ACCESS_TTL" default:"15m"`
}

func NewJWTConfig() (JWTConfig, error) {
	var jwtConfig JWTConfig
	if err := envconfig.Process("JWT", &jwtConfig); err != nil {
		return JWTConfig{}, fmt.Errorf("jwt process from env: %w", err)
	}

	return jwtConfig, nil
}

type AccessToken struct {
	SessionID uuid.UUID `json:"session_id"`
	jwt.RegisteredClaims
}

type Manager struct {
	secret    []byte
	accessTTL time.Duration
}

func NewManager(config JWTConfig) (*Manager, error) {
	if len(config.Secret) < 32 {
		return nil, fmt.Errorf("JWT secret must be at least 32 bytes for HS256")
	}
	if config.AccessTTL <= 0 {
		return nil, fmt.Errorf("access token TTL must be positive")
	}

	return &Manager{
		secret:    []byte(config.Secret),
		accessTTL: config.AccessTTL,
	}, nil
}

func (m *Manager) GenerateAccessToken(
	userID uuid.UUID,
	sessionID uuid.UUID,
) (string, time.Time, error) {
	if userID == uuid.Nil || sessionID == uuid.Nil {
		return "", time.Time{}, fmt.Errorf("user ID and session ID must not be nil UUIDs")
	}

	now := time.Now().UTC()
	expiresAt := jwt.NewNumericDate(now.Add(m.accessTTL))
	claims := AccessToken{
		SessionID: sessionID,
		RegisteredClaims: jwt.RegisteredClaims{
			Subject:   userID.String(),
			IssuedAt:  jwt.NewNumericDate(now),
			ExpiresAt: expiresAt,
		},
	}

	token := jwt.NewWithClaims(jwt.SigningMethodHS256, claims)
	signedToken, err := token.SignedString(m.secret)
	if err != nil {
		return "", time.Time{}, fmt.Errorf("sign access token: %w", err)
	}

	return signedToken, expiresAt.Time, nil
}

func (m *Manager) ParseAccessToken(tokenString string) (*AccessToken, error) {
	claims := &AccessToken{}
	token, err := jwt.ParseWithClaims(
		tokenString,
		claims,
		func(_ *jwt.Token) (any, error) {
			return m.secret, nil
		},
		jwt.WithValidMethods([]string{jwt.SigningMethodHS256.Alg()}),
		jwt.WithExpirationRequired(),
		jwt.WithIssuedAt(),
	)
	if err != nil {
		return nil, fmt.Errorf("parse access token: %w", err)
	}
	if !token.Valid {
		return nil, fmt.Errorf("access token is invalid")
	}

	userID, err := uuid.Parse(claims.Subject)
	if err != nil || userID == uuid.Nil {
		return nil, fmt.Errorf("access token subject must be a non-nil UUID")
	}
	if claims.SessionID == uuid.Nil {
		return nil, fmt.Errorf("access token session ID must be a non-nil UUID")
	}

	return claims, nil
}

func GenerateRefreshToken() (string, error) {
	tokenBytes := make([]byte, 32)
	if _, err := rand.Read(tokenBytes); err != nil {
		return "", fmt.Errorf("generate refresh token: %w", err)
	}

	return base64.RawURLEncoding.EncodeToString(tokenBytes), nil
}

func HashRefreshToken(token string) string {
	hash := sha256.Sum256([]byte(token))
	return hex.EncodeToString(hash[:])
}
