package activities_service

import (
	"context"
	"fmt"
	"slices"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (s *ActivitiesService) PatchActivity(
	ctx context.Context,
	patch domain.ActivityPatch,
	userID uuid.UUID,
	activityID uuid.UUID,
) (domain.Activity, error) {
	if userID == uuid.Nil {
		return domain.Activity{}, core_errors.ErrUnauthorized
	}
	if activityID == uuid.Nil {
		return domain.Activity{}, fmt.Errorf("activity ID must not be nil: %w", core_errors.ErrInvalidRequest)
	}
	if !patch.Title.Set && !patch.Description.Set && !patch.LocationText.Set && !patch.CityID.Set &&
		!patch.StartsAt.Set && !patch.EndsAt.Set && !patch.Capacity.Set && !patch.InterestIDs.Set {
		return domain.Activity{}, fmt.Errorf("activity patch must contain at least one field: %w", core_errors.ErrInvalidRequest)
	}

	activity, err := s.activitiesRepository.PatchActivity(ctx, patch, activityID, userID,
		func(data domain.PatchActivityData) (domain.Activity, error) {
			if data.Activity.OrganizerID != userID {
				return domain.Activity{}, core_errors.ErrActivityForbidden
			}
			if data.Activity.CancelledAt != nil {
				return domain.Activity{}, core_errors.ErrActivityCancelled
			}
			if !data.Activity.StartsAt.After(time.Now()) {
				return domain.Activity{}, core_errors.ErrActivityStarted
			}
			if data.HasOtherParticipants {
				return domain.Activity{}, core_errors.ErrActivityHasParticipants
			}

			updated := data.Activity
			updated.InterestIDs = slices.Clone(data.Activity.InterestIDs)
			if patch.Title.Set {
				if patch.Title.Value == nil {
					return domain.Activity{}, core_errors.ErrTitleInvalid
				}
				updated.Title = *patch.Title.Value
			}
			if patch.Description.Set {
				updated.Description = patch.Description.Value
			}
			if patch.LocationText.Set {
				if patch.LocationText.Value == nil {
					return domain.Activity{}, core_errors.ErrLocationTextInvalid
				}
				updated.LocationText = *patch.LocationText.Value
			}
			if patch.CityID.Set {
				if patch.CityID.Value == nil {
					return domain.Activity{}, core_errors.ErrInvalidCity
				}
				updated.CityID = *patch.CityID.Value
			}
			if patch.StartsAt.Set {
				if patch.StartsAt.Value == nil {
					return domain.Activity{}, core_errors.ErrStartsAtInvalid
				}
				updated.StartsAt = *patch.StartsAt.Value
			}
			if patch.EndsAt.Set {
				updated.EndsAt = patch.EndsAt.Value
			}
			if patch.Capacity.Set {
				if patch.Capacity.Value == nil {
					return domain.Activity{}, core_errors.ErrCapacityInvalid
				}
				updated.Capacity = *patch.Capacity.Value
			}
			if patch.InterestIDs.Set {
				if patch.InterestIDs.Value == nil {
					return domain.Activity{}, core_errors.ErrInvalidInterests
				}
				updated.InterestIDs = slices.Clone(*patch.InterestIDs.Value)
			}

			updated.StartsAt = updated.StartsAt.Truncate(time.Microsecond)
			if updated.EndsAt != nil {
				endsAt := updated.EndsAt.Truncate(time.Microsecond)
				updated.EndsAt = &endsAt
			}
			if err := updated.Validate(); err != nil {
				return domain.Activity{}, fmt.Errorf("validate patched activity: %w", err)
			}
			for _, interval := range data.Schedule {
				endsAt := interval.StartsAt.Add(2 * time.Hour)
				if interval.EndsAt != nil {
					endsAt = *interval.EndsAt
				}
				if !updated.StartsAt.After(endsAt) && !interval.StartsAt.After(*updated.EndsAt) {
					return domain.Activity{}, core_errors.ErrScheduleConflict
				}
			}
			return updated, nil
		})
	if err != nil {
		return domain.Activity{}, fmt.Errorf("patch activity: %w", err)
	}
	return activity, nil
}
