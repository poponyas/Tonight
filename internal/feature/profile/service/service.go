package profile_service

import (
	"context"
	"io"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	profile_repository "github.com/poponyas/Tonight/internal/feature/profile/repository"
)

type ProfileService struct {
	profileRepository ProfileRepository
	s3Client          S3Client
}

type ProfileRepository interface {
	GetProfile(
		ctx context.Context,
		userID uuid.UUID,
	) (domain.Profile, domain.City, error)

	GetOtherProfile(
		ctx context.Context,
		userID uuid.UUID,
	) (domain.Profile, domain.City, error)

	GetCity(
		ctx context.Context,
		cityID int64,
	) (bool, error)

	PatchProfile(
		ctx context.Context,
		params profile_repository.PatchProfileParams,
	) (domain.Profile, domain.City, error)

	DeleteProfile(
		ctx context.Context,
		userID uuid.UUID,
		decide func(domain.LeaveActivityData) (bool, error),
	) (*string, error)

	UpdateInterests(
		ctx context.Context,
		userID uuid.UUID,
		interestIDs []int64,
	) ([]domain.Interest, error)

	UpdateAvatar(
		ctx context.Context,
		userID uuid.UUID,
		newAvatarObjectKey *string,
	) (*string, error)
}

type S3Client interface {
	Upload(
		ctx context.Context,
		objectKey string,
		object io.ReadSeeker,
		objectSize int64,
		objectType string,
	) error

	GetURL(
		ctx context.Context,
		objectKey string,
	) (string, time.Time, error)

	Delete(
		ctx context.Context,
		objectKey string,
	) error
}

func NewProfileService(
	profileRepository ProfileRepository,
	s3Client S3Client,
) *ProfileService {
	return &ProfileService{
		profileRepository: profileRepository,
		s3Client:          s3Client,
	}
}
