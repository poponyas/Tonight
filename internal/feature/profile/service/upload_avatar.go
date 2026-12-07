package profile_service

import (
	"context"
	"errors"
	"fmt"
	"io"
	"time"

	"github.com/google/uuid"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	"go.uber.org/zap"
)

const MaxAvatarSize int64 = 5 << 20

func (s *ProfileService) UploadAvatar(
	ctx context.Context,
	userID uuid.UUID,
	object io.ReadSeeker,
	objectSize int64,
	objectType string,
) error {
	if userID == uuid.Nil {
		return fmt.Errorf("user ID must not be nil: %w", core_errors.ErrUnauthorized)
	}
	if object == nil || objectSize <= 0 {
		return fmt.Errorf("avatar must not be empty: %w", core_errors.ErrInvalidRequest)
	}
	if objectSize > MaxAvatarSize {
		return core_errors.ErrAvatarTooLarge
	}
	var extension string
	switch objectType {
	case "image/jpeg":
		extension = ".jpg"
	case "image/png":
		extension = ".png"
	default:
		return core_errors.ErrUnsupportedImageType
	}

	newAvatarObjectKey := fmt.Sprintf("avatars/%s/%s%s", userID, uuid.New(), extension)
	if err := s.s3Client.Upload(ctx, newAvatarObjectKey, object, objectSize, objectType); err != nil {
		s.cleanupAvatar(ctx, newAvatarObjectKey)
		return fmt.Errorf("upload avatar: %w", err)
	}

	oldObjectKey, err := s.profileRepository.UpdateAvatar(ctx, userID, &newAvatarObjectKey)
	if err != nil {
		if !errors.Is(err, core_errors.ErrTransactionOutcomeUnknown) {
			s.cleanupAvatar(ctx, newAvatarObjectKey)
		}
		return fmt.Errorf("update avatar: %w", err)
	}
	if oldObjectKey != nil {
		s.cleanupAvatar(ctx, *oldObjectKey)
	}
	return nil
}

func (s *ProfileService) cleanupAvatar(ctx context.Context, objectKey string) {
	cleanupCtx, cancel := context.WithTimeout(context.WithoutCancel(ctx), 5*time.Second)
	defer cancel()
	if err := s.s3Client.Delete(cleanupCtx, objectKey); err != nil {
		if log := core_logger.FromContext(ctx); log != nil {
			log.Error("clean up avatar object", zap.String("object_key", objectKey), zap.Error(err))
		}
	}
}
