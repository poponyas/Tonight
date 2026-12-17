package core_s3

import (
	"bytes"
	"io"
	"net/http"
	"net/http/httptest"
	"net/url"
	"strings"
	"sync"
	"testing"
	"time"
)

func testConfig(endpoint string) Config {
	return Config{
		Endpoint:        endpoint,
		Region:          "us-east-1",
		Bucket:          "avatars",
		AccessKeyID:     "test-access",
		SecretAccessKey: "test-secret",
		UsePathStyle:    true,
		OpTimeout:       time.Second,
		PresignTTL:      10 * time.Minute,
	}
}

func TestPublicEndpoint(t *testing.T) {
	var methods []string
	var mu sync.Mutex
	server := httptest.NewServer(http.HandlerFunc(func(rw http.ResponseWriter, r *http.Request) {
		mu.Lock()
		methods = append(methods, r.Method)
		mu.Unlock()
		if r.URL.Path != "/avatars/users/photo.png" {
			t.Errorf("unexpected object path: %q", r.URL.Path)
		}
		if r.Header.Get("Authorization") == "" {
			t.Error("internal S3 request must be signed")
		}
		if r.Method == http.MethodPut {
			data, err := io.ReadAll(r.Body)
			if err != nil || string(data) != "avatar" {
				t.Errorf("unexpected upload: %q, %v", data, err)
			}
		}
		rw.WriteHeader(http.StatusNoContent)
	}))
	defer server.Close()
	cfg := testConfig(server.URL)
	cfg.PublicEndpoint = "https://media.example.invalid"
	client, err := NewClient(t.Context(), cfg)
	if err != nil {
		t.Fatal(err)
	}
	if err := client.Upload(t.Context(), "users/photo.png", bytes.NewReader([]byte("avatar")), 6, "image/png"); err != nil {
		t.Fatal(err)
	}
	signedURL, expiresAt, err := client.GetURL(t.Context(), "users/photo.png")
	if err != nil {
		t.Fatal(err)
	}
	parsed, err := url.Parse(signedURL)
	if err != nil {
		t.Fatal(err)
	}
	if parsed.Scheme != "https" || parsed.Host != "media.example.invalid" || parsed.Path != "/avatars/users/photo.png" {
		t.Fatal("presigned URL must use the public HTTPS endpoint and object path")
	}
	if parsed.Query().Get("X-Amz-Signature") == "" || parsed.Query().Get("X-Amz-SignedHeaders") != "host" {
		t.Fatal("public URL must include a signature covering its host")
	}
	if remaining := time.Until(expiresAt); remaining < 9*time.Minute || remaining > cfg.PresignTTL {
		t.Errorf("unexpected presigned URL lifetime: %s", remaining)
	}
	if err := client.Delete(t.Context(), "users/photo.png"); err != nil {
		t.Fatal(err)
	}
	mu.Lock()
	defer mu.Unlock()
	if strings.Join(methods, ",") != "PUT,DELETE" {
		t.Errorf("only upload and delete should contact the internal endpoint: %v", methods)
	}
}

func TestPublicEndpointFallback(t *testing.T) {
	client, err := NewClient(t.Context(), testConfig("http://127.0.0.1:8333"))
	if err != nil {
		t.Fatal(err)
	}
	signedURL, _, err := client.GetURL(t.Context(), "photo.png")
	if err != nil {
		t.Fatal(err)
	}
	parsed, err := url.Parse(signedURL)
	if err != nil {
		t.Fatal(err)
	}
	if parsed.Scheme != "http" || parsed.Host != "127.0.0.1:8333" {
		t.Fatal("without a public endpoint, local development must use the existing endpoint")
	}
}

func TestInvalidPublicEndpoint(t *testing.T) {
	for _, endpoint := range []string{"media.example.invalid", "ftp://media.example.invalid", "https://user:password@media.example.invalid", "https://media.example.invalid/path", "https://media.example.invalid?query=value", "https://media.example.invalid#fragment"} {
		t.Run(endpoint, func(t *testing.T) {
			cfg := testConfig("http://127.0.0.1:8333")
			cfg.PublicEndpoint = endpoint
			if _, err := NewClient(t.Context(), cfg); err == nil {
				t.Fatal("invalid public endpoint was accepted")
			}
		})
	}
}
