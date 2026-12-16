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
	WaitlistStatistics(
		ctx context.Context,
		filter domain.WaitlistStatisticsFilter,
	) ([]domain.WaitlistWeekStatistics, error)

	AppStatistics(
		ctx context.Context,
		filter domain.AppStatisticsFilter,
	) (domain.AppStatistics, error)

	MyStatistics(
		ctx context.Context,
		userID uuid.UUID,
		year int64,
		month int64,
	) (domain.MyActivityStatistics, error)

	RelevanceOfCategoriesByCity(
		ctx context.Context,
		filter domain.CategoryCityStatisticsFilter,
	) ([]domain.CategoryCityStatistics, error)

	GetParticipants(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
		filter domain.ActivityParticipantsFilter,
	) (activities_service.ActivityParticipantsResult, error)

	GetActivities(
		ctx context.Context,
		filter domain.ActivitiesFilter,
	) (domain.ActivitiesPage, error)

	GetFutureActivities(
		ctx context.Context,
		userID uuid.UUID,
		filter domain.FutureActivitiesFilter,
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
		activityID int64,
		userID uuid.UUID,
	) (domain.ActivityDetails, error)

	JoinActivity(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
		allowWaitlist bool,
	) (domain.Registration, error)

	LeaveActivity(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
	) error

	PatchActivity(
		ctx context.Context,
		patch domain.ActivityPatch,
		userID uuid.UUID,
		activityID int64,
	) (domain.Activity, error)

	DeleteActivity(
		ctx context.Context,
		userID uuid.UUID,
		activityID int64,
	) error
}

func NewHTTPActivitiesTransport(
	activitiesService ActivitiesService,
) *HTTPActivitiesTransport {
	return &HTTPActivitiesTransport{
		activitiesService: activitiesService,
	}
}
