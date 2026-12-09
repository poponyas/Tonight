package activities_transport

import (
	"context"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

type HTTPActivitiesTransport struct {
	activitiesService ActivitiesService
}

type ActivitiesService interface {
	GetParticipants(
		ctx context.Context,
		activityID uuid.UUID,
		userID uuid.UUID,
		filter domain.ActivityParticipantsFilter,
	) (activities_service.ActivityParticipantsResult, error)

	GetActivities(
		ctx context.Context,
		filter domain.ActivitiesFilter,
	) (domain.ActivitiesPage, error)

	GetMyActivities(
		ctx context.Context,
		userID uuid.UUID,
		filter domain.MyActivitiesFilter,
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

	LeaveActivity(
		ctx context.Context,
		activityID uuid.UUID,
		userID uuid.UUID,
	) error

	PatchActivity(
		ctx context.Context,
		patch domain.ActivityPatch,
		userID uuid.UUID,
		activityID uuid.UUID,
	) (domain.Activity, error)

	DeleteActivity(
		ctx context.Context,
		userID uuid.UUID,
		activityID uuid.UUID,
	) error
}

func NewHTTPActivitiesTransport(
	activitiesService ActivitiesService,
) *HTTPActivitiesTransport {
	return &HTTPActivitiesTransport{
		activitiesService: activitiesService,
	}
}
