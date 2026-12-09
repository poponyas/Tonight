package activities_service

import (
	"context"
	"fmt"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

type ActivityParticipantResult struct {
	UserID             uuid.UUID
	DisplayName        string
	AvatarURL          *string
	AvatarURLExpiresAt *time.Time
}

type ActivityParticipantsResult struct {
	Items   []ActivityParticipantResult
	Limit   int
	Offset  int
	HasMore bool
}

func (s *ActivitiesService) GetParticipants(
	ctx context.Context,
	activityID uuid.UUID,
	userID uuid.UUID,
	filter domain.ActivityParticipantsFilter,
) (ActivityParticipantsResult, error) {
	if userID == uuid.Nil {
		return ActivityParticipantsResult{}, core_errors.ErrUnauthorized
	}
	if activityID == uuid.Nil {
		return ActivityParticipantsResult{}, fmt.Errorf("activity ID must not be nil: %w", core_errors.ErrInvalidRequest)
	}
	limit := 20
	if filter.Limit != nil {
		limit = *filter.Limit
	}
	if limit < 1 || limit > 100 {
		return ActivityParticipantsResult{}, fmt.Errorf("limit must be between 1 and 100: %w", core_errors.ErrInvalidRequest)
	}
	offset := 0
	if filter.Offset != nil {
		offset = *filter.Offset
	}
	if offset < 0 {
		return ActivityParticipantsResult{}, fmt.Errorf("offset must not be negative: %w", core_errors.ErrInvalidRequest)
	}

	participants, err := s.activitiesRepository.GetParticipants(ctx, activityID, domain.ActivityParticipantsQuery{
		Limit:  limit + 1,
		Offset: offset,
	})
	if err != nil {
		return ActivityParticipantsResult{}, fmt.Errorf("get activity participants: %w", err)
	}
	hasMore := len(participants) > limit
	if hasMore {
		participants = participants[:limit]
	}
	result := ActivityParticipantsResult{
		Items:   make([]ActivityParticipantResult, len(participants)),
		Limit:   limit,
		Offset:  offset,
		HasMore: hasMore,
	}
	for i, participant := range participants {
		item := ActivityParticipantResult{UserID: participant.UserID, DisplayName: participant.DisplayName}
		if participant.AvatarObjectKey != nil {
			url, expiresAt, err := s.avatarURLProvider.GetURL(ctx, *participant.AvatarObjectKey)
			if err != nil {
				return ActivityParticipantsResult{}, fmt.Errorf("get participant avatar URL: %w", err)
			}
			item.AvatarURL = &url
			item.AvatarURLExpiresAt = &expiresAt
		}
		result.Items[i] = item
	}
	return result, nil
}
