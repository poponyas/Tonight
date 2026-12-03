package profile_service

import (
	"context"
	"fmt"
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type ProfileResult struct {
	Profile            domain.Profile
	City               domain.City
	AvatarURL          *string
	AvatarURLExpiresAt *time.Time
}

func (s *ProfileService) buildProfileResult(
	ctx context.Context,
	profile domain.Profile,
	city domain.City,
) (ProfileResult, error) {
	result := ProfileResult{Profile: profile, City: city}
	if profile.AvatarObjectKey == nil {
		return result, nil
	}
	url, expiresAt, err := s.s3Client.GetURL(ctx, *profile.AvatarObjectKey)
	if err != nil {
		return ProfileResult{}, fmt.Errorf("get avatar URL: %w", err)
	}
	result.AvatarURL = &url
	result.AvatarURLExpiresAt = &expiresAt
	return result, nil
}
