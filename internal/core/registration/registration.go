package registration

import (
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"fmt"
	"math/big"
)

func GenerateToken() (string, error) {
	tokenBytes := make([]byte, 32)

	if _, err := rand.Read(tokenBytes); err != nil {
		return "", fmt.Errorf("generate registration token: %w", err)
	}

	return base64.RawURLEncoding.EncodeToString(tokenBytes), nil
}

func HashToken(token string) string {
	hash := sha256.Sum256([]byte(token))
	return hex.EncodeToString(hash[:])
}

func GenerateCode() (string, error) {
	number, err := rand.Int(rand.Reader, big.NewInt(1_000_000))
	if err != nil {
		return "", fmt.Errorf("generate registration code: %w", err)
	}

	return fmt.Sprintf("%06d", number.Int64()), nil
}

func HashCode(secret []byte, tokenHash, code string) (string, error) {
	return hashCode(secret, "registration-code", tokenHash, code)
}

func HashPasswordResetCode(secret []byte, userID, code string) (string, error) {
	return hashCode(secret, "password-reset-code", userID, code)
}

func hashCode(secret []byte, purpose, binding, code string) (string, error) {
	if len(secret) < 32 {
		return "", fmt.Errorf("code secret must be at least 32 bytes")
	}

	mac := hmac.New(sha256.New, secret)

	mac.Write([]byte(purpose))
	mac.Write([]byte{0})
	mac.Write([]byte(binding))
	mac.Write([]byte{0})
	mac.Write([]byte(code))

	return hex.EncodeToString(mac.Sum(nil)), nil
}
