package activities_transport

import (
	"context"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
)

type HTTPActivitiesTransport struct {
	activitiesService ActivitiesService
}

type ActivitiesService interface {
	GetActivities(
		ctx context.Context,
		filter domain.ActivitiesFilter,
	) (domain.ActivitiesPage, error)

	CreateActivity(
		ctx context.Context,
		activity domain.Activity,
	) (domain.Activity, error)

	GetActivity(
		ctx context.Context,
		activityID uuid.UUID,
		userID uuid.UUID,
	) (domain.ActivityDetails, error)

	JoinActivity(
		ctx context.Context,
		activityID uuid.UUID,
		userID uuid.UUID,
		allowWaitlist bool,
	) (domain.Registration, error)
}

func NewHTTPActivitiesTransport(
	activitiesService ActivitiesService,
) *HTTPActivitiesTransport {
	return &HTTPActivitiesTransport{
		activitiesService: activitiesService,
	}
}
