package activities_repository

import (
	"context"
	"fmt"

	"github.com/google/uuid"
	"github.com/poponyas/Tonight/internal/core/domain"
	core_errors "github.com/poponyas/Tonight/internal/core/errors"
)

func (r *ActivitiesRepository) GetActivity(
	ctx context.Context,
	activityID uuid.UUID,
	userID uuid.UUID,
) (domain.ActivityDetails, error) {
	ctx, cancel := context.WithTimeout(ctx, r.pool.OpTimeout)
	defer cancel()

	const query = `
		SELECT a.id, a.organizer_id, a.category_id, a.city_id,
		       a.title, a.description, a.location_text, a.starts_at,
		       COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours'),
		       a.capacity, a.cancelled_at, a.cancellation_reason,
		       a.created_at, a.updated_at, c.name, ca.name,
		       i.id, i.category_id, i.name, i.is_active,
		       COALESCE(participation.confirmed_count, 0),
		       a.capacity - COALESCE(participation.confirmed_count, 0) AS available_places,
		       own_registration.state
		FROM activities AS a
		JOIN cities AS c ON c.id = a.city_id
		JOIN categories AS ca ON ca.id = a.category_id
		LEFT JOIN activity_interests AS ai ON ai.activity_id = a.id
		LEFT JOIN interests AS i ON i.id = ai.interest_id
		LEFT JOIN (
			SELECT r.activity_id, count(*) AS confirmed_count
			FROM registrations AS r
			WHERE r.activity_id = $1 AND r.state = 'confirmed'
			GROUP BY r.activity_id
		) AS participation ON participation.activity_id = a.id
		LEFT JOIN registrations AS own_registration
		  ON own_registration.activity_id = a.id
		 AND own_registration.user_id = $2
		 AND own_registration.state IN ('confirmed', 'waitlisted')
		WHERE a.id = $1
		ORDER BY i.id
	`

	rows, err := r.pool.Pool.Query(ctx, query, activityID, userID)
	if err != nil {
		return domain.ActivityDetails{}, fmt.Errorf("query activity details: %w", err)
	}
	defer rows.Close()

	details := domain.ActivityDetails{
		Activity: domain.Activity{
			InterestIDs: make([]int64, 0),
		},
		Interests: make([]domain.Interest, 0),
	}
	found := false
	for rows.Next() {
		var interestID, interestCategoryID *int64
		var interestName *string
		var interestActive *bool
		if err := rows.Scan(
			&details.ID,
			&details.OrganizerID,
			&details.CategoryID,
			&details.CityID,
			&details.Title,
			&details.Description,
			&details.LocationText,
			&details.StartsAt,
			&details.EndsAt,
			&details.Capacity,
			&details.CancelledAt,
			&details.CancellationReason,
			&details.CreatedAt,
			&details.UpdatedAt,
			&details.CityName,
			&details.CategoryName,
			&interestID,
			&interestCategoryID,
			&interestName,
			&interestActive,
			&details.ConfirmedCount,
			&details.AvailablePlaces,
			&details.ParticipationState,
		); err != nil {
			return domain.ActivityDetails{}, fmt.Errorf("scan activity details: %w", err)
		}
		found = true
		if interestID != nil {
			details.InterestIDs = append(details.InterestIDs, *interestID)
			details.Interests = append(details.Interests, domain.Interest{
				ID:         *interestID,
				CategoryID: *interestCategoryID,
				Name:       *interestName,
				IsActive:   *interestActive,
			})
		}
	}
	if err := rows.Err(); err != nil {
		return domain.ActivityDetails{}, fmt.Errorf("read activity details: %w", err)
	}
	if !found {
		return domain.ActivityDetails{}, core_errors.ErrActivityNotFound
	}

	return details, nil
}
