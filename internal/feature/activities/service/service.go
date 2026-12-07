package activities_service

import (
	"context"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type ActivitiesService struct {
	activitiesRepository ActivitiesRepository
}

type ActivitiesRepository interface {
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

	CreateActivity(
		ctx context.Context,
		activity domain.Activity,
		checkSchedule func([]domain.ActivityInterval) error,
	) (domain.Activity, error)
}

func NewActivitiesService(
	activitiesRepository ActivitiesRepository,
) *ActivitiesService {
	return &ActivitiesService{
		activitiesRepository: activitiesRepository,
	}
}
