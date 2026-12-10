package profile_transport

import (
	"context"
	"io"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	profile_service "github.com/poponyas/Tonight/internal/feature/profile/service"
)

const maxBytesRead = 1 << 20

type HTTPProfileTransport struct {
	profileService ProfileService
}

type ProfileService interface {
	GetProfile(
		ctx context.Context,
		userID uuid.UUID,
	) (profile_service.ProfileResult, error)

	GetOtherProfile(
		ctx context.Context,
		userID uuid.UUID,
	) (profile_service.ProfileResult, error)

	PatchProfile(
		ctx context.Context,
		userID uuid.UUID,
		patch profile_service.PatchProfileInput,
	) (profile_service.ProfileResult, error)

	DeleteProfile(
		ctx context.Context,
		userID uuid.UUID,
	) error

	UpdateInterests(
		ctx context.Context,
		userID uuid.UUID,
		interestIDs []int64,
	) ([]domain.Interest, error)

	UploadAvatar(
		ctx context.Context,
		userID uuid.UUID,
		object io.ReadSeeker,
		objectSize int64,
		objectType string,
	) error

	DeleteAvatar(
		ctx context.Context,
		userID uuid.UUID,
	) error
}

func NewHTTPProfileTransport(
	profileService ProfileService,
) *HTTPProfileTransport {
	return &HTTPProfileTransport{
		profileService: profileService,
	}
}
