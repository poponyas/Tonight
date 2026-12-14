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
	WaitlistStatistics(
		ctx context.Context,
		dateFrom time.Time,
		dateTo time.Time,
		cityID *int64,
	) ([]domain.WaitlistWeekStatistics, error)

	AppStatistics(
		ctx context.Context,
		dateFrom time.Time,
		dateTo time.Time,
	) (domain.AppStatistics, error)

	MyStatistics(
		ctx context.Context,
		userID uuid.UUID,
		year int64,
		month int64,
	) (domain.MyActivityStatistics, error)

	RefreshActivityStatistics(ctx context.Context) error

	RelevanceOfCategoriesByCity(
		ctx context.Context,
		dateFrom time.Time,
		dateTo time.Time,
		cityID *int64,
		minActivities int64,
	) ([]domain.CategoryCityStatistics, error)

	GetParticipants(
		ctx context.Context,
		activityID int64,
		query domain.ActivityParticipantsQuery,
	) ([]domain.ActivityParticipant, error)

	JoinActivity(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
		decide func(domain.JoinActivityData) (domain.Registration, error),
	) (domain.Registration, error)

	GetActivity(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
	) (domain.ActivityDetails, error)

	GetActivities(
		ctx context.Context,
		query domain.ActivitiesQuery,
	) ([]domain.ActivityListItem, error)

	GetFutureActivities(
		ctx context.Context,
		userID uuid.UUID,
		query domain.FutureActivitiesQuery,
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
		activityID int64,
	) (uuid.UUID, error)

	LeaveActivity(
		ctx context.Context,
		activityID int64,
		userID uuid.UUID,
		decide func(domain.LeaveActivityData) (bool, error),
	) error

	PatchActivity(
		ctx context.Context,
		patch domain.ActivityPatch,
		activityID int64,
		userID uuid.UUID,
		decide func(domain.PatchActivityData) (domain.Activity, error),
		checkSchedule func(bool) error,
	) (domain.Activity, error)

	DeleteActivity(
		ctx context.Context,
		userID uuid.UUID,
		activityID int64,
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
