package core_s3

import (
	"context"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strconv"
	"time"

	"github.com/aws/aws-sdk-go-v2/aws"
	"github.com/aws/aws-sdk-go-v2/config"
	"github.com/aws/aws-sdk-go-v2/credentials"
	"github.com/aws/aws-sdk-go-v2/service/s3"
)

type Client struct {
	client        *s3.Client
	presignClient *s3.PresignClient
	bucket        string
	opTimeout     time.Duration
	presignTTL    time.Duration
}

func NewClient(ctx context.Context, cfg Config) (*Client, error) {
	if err := cfg.validate(); err != nil {
		return nil, fmt.Errorf("validate S3 client config: %w", err)
	}

	sdkConfig, err := config.LoadDefaultConfig(
		ctx,
		config.WithRegion(cfg.Region),
		config.WithCredentialsProvider(credentials.NewStaticCredentialsProvider(
			cfg.AccessKeyID,
			cfg.SecretAccessKey,
			"",
		)),
		config.WithHTTPClient(&http.Client{Timeout: cfg.OpTimeout}),
	)
	if err != nil {
		return nil, fmt.Errorf("load S3 SDK config: %w", err)
	}

	client := s3.NewFromConfig(sdkConfig, func(options *s3.Options) {
		options.BaseEndpoint = aws.String(cfg.Endpoint)
		options.UsePathStyle = cfg.UsePathStyle
	})
	publicEndpoint := cfg.PublicEndpoint
	if publicEndpoint == "" {
		publicEndpoint = cfg.Endpoint
	}
	publicClient := s3.NewFromConfig(sdkConfig, func(options *s3.Options) {
		options.BaseEndpoint = aws.String(publicEndpoint)
		options.UsePathStyle = cfg.UsePathStyle
	})
	presignClient := s3.NewPresignClient(publicClient, func(options *s3.PresignOptions) {
		options.Expires = cfg.PresignTTL
	})

	return &Client{
		client:        client,
		presignClient: presignClient,
		bucket:        cfg.Bucket,
		opTimeout:     cfg.OpTimeout,
		presignTTL:    cfg.PresignTTL,
	}, nil
}

func (cl *Client) Upload(
	ctx context.Context,
	objectKey string,
	object io.ReadSeeker,
	objectSize int64,
	objectType string,
) error {
	if objectKey == "" {
		return fmt.Errorf("object key must not be empty")
	}

	if object == nil {
		return fmt.Errorf("object body must not be nil")
	}

	if objectSize < 0 {
		return fmt.Errorf("object size must not be negative")
	}

	ctx, cancel := context.WithTimeout(ctx, cl.opTimeout)
	defer cancel()

	_, err := cl.client.PutObject(ctx, &s3.PutObjectInput{
		Bucket:        &cl.bucket,
		Key:           &objectKey,
		Body:          object,
		ContentLength: &objectSize,
		ContentType:   &objectType,
	})

	if err != nil {
		return fmt.Errorf("upload S3 object: %w", err)
	}

	return nil
}

func (cl *Client) GetURL(
	ctx context.Context,
	objectKey string,
) (string, time.Time, error) {
	if objectKey == "" {
		return "", time.Time{}, fmt.Errorf("object key must not be empty")
	}

	output, err := cl.presignClient.PresignGetObject(ctx, &s3.GetObjectInput{
		Bucket: &cl.bucket,
		Key:    &objectKey,
	})

	if err != nil {
		return "", time.Time{}, fmt.Errorf("presign S3 get object: %w", err)
	}

	parsedURL, err := url.Parse(output.URL)
	if err != nil {
		return "", time.Time{}, fmt.Errorf("parse presigned S3 URL: %w", err)
	}

	signedAt, expiresSecondsRaw := parsedURL.Query().Get("X-Amz-Date"), parsedURL.Query().Get("X-Amz-Expires")
	signedDate, err := time.Parse("20060102T150405Z", signedAt)
	if err != nil {
		return "", time.Time{}, fmt.Errorf("parse S3 signing time: %w", err)
	}

	expiresAtSeconds, err := strconv.ParseInt(expiresSecondsRaw, 10, 64)
	if err != nil {
		return "", time.Time{}, fmt.Errorf("parse S3 URL expiry seconds: %w", err)
	}

	if expiresAtSeconds <= 0 {
		return "", time.Time{}, fmt.Errorf("presigned S3 URL expiry must be positive")
	}
	urlExpiresAt := signedDate.Add(time.Duration(expiresAtSeconds) * time.Second)
	return output.URL, urlExpiresAt, nil
}

func (cl *Client) Delete(
	ctx context.Context,
	objectKey string,
) error {
	if objectKey == "" {
		return fmt.Errorf("object key must not be empty")
	}

	ctx, cancel := context.WithTimeout(ctx, cl.opTimeout)
	defer cancel()

	_, err := cl.client.DeleteObject(ctx, &s3.DeleteObjectInput{
		Bucket: &cl.bucket,
		Key:    &objectKey,
	})

	if err != nil {
		return fmt.Errorf("delete S3 object: %w", err)
	}

	return nil
}
