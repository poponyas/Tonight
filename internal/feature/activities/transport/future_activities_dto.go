package activities_transport

import (
	"time"

	"github.com/poponyas/Tonight/internal/core/domain"
)

type GetFutureActivitiesInput struct {
	CityID   int64      `json:"city_id"`
	TimeFrom time.Time  `json:"time_from"`
	TimeTo   *time.Time `json:"time_to,omitempty"`
	Limit    *int       `json:"limit,omitempty"`
	Offset   *int       `json:"offset,omitempty"`
}

func (input GetFutureActivitiesInput) toDomain() domain.FutureActivitiesFilter {
	return domain.FutureActivitiesFilter{
		CityID:   input.CityID,
		TimeFrom: input.TimeFrom,
		TimeTo:   input.TimeTo,
		Limit:    input.Limit,
		Offset:   input.Offset,
	}
}
