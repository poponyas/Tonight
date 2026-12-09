package activities_service

import (
	"context"
	"time"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type ActivitiesService struct {
	activitiesRepository ActivitiesRepository
	avatarURLProvider    AvatarURLProvider
}

type AvatarURLProvider interface {
	GetURL(ctx context.Context, objectKey string) (string, time.Time, error)
}

type ActivitiesRepository interface {
	GetParticipants(
		ctx context.Context,
		activityID uuid.UUID,
		query domain.ActivityParticipantsQuery,
	) ([]domain.ActivityParticipant, error)

	JoinActivity(
		ctx context.Context,
		activityID uuid.UUID,
		userID uuid.UUID,
		decide func(domain.JoinActivityData) (domain.Registration, error),
	) (domain.Registration, error)

	GetActivity(
		ctx context.Context,
		activityID uuid.UUID,
		userID uuid.UUID,
	) (domain.ActivityDetails, error)

	GetActivities(
		ctx context.Context,
		query domain.ActivitiesQuery,
	) ([]domain.ActivityListItem, error)

	GetMyActivities(
		ctx context.Context,
		userID uuid.UUID,
		query domain.MyActivitiesQuery,
	) ([]domain.ActivityListItem, error)

	CreateActivity(
		ctx context.Context,
		activity domain.Activity,
		checkSchedule func([]domain.ActivityInterval) error,
	) (domain.Activity, error)

	GetOrganizerID(
		ctx context.Context,
		activityID uuid.UUID,
	) (uuid.UUID, error)

	LeaveActivity(
		ctx context.Context,
		activityID uuid.UUID,
		userID uuid.UUID,
		decide func(domain.LeaveActivityData) (bool, error),
	) error

	PatchActivity(
		ctx context.Context,
		patch domain.ActivityPatch,
		activityID uuid.UUID,
		userID uuid.UUID,
		decide func(domain.PatchActivityData) (domain.Activity, error),
	) (domain.Activity, error)

	DeleteActivity(
		ctx context.Context,
		userID uuid.UUID,
		activityID uuid.UUID,
		decide func(domain.Activity) (bool, error),
	) error
}

func NewActivitiesService(
	activitiesRepository ActivitiesRepository,
	avatarURLProvider AvatarURLProvider,
) *ActivitiesService {
	return &ActivitiesService{
		activitiesRepository: activitiesRepository,
		avatarURLProvider:    avatarURLProvider,
	}
}
