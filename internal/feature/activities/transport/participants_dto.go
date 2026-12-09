package activities_transport

import (
	"time"

	"github.com/google/uuid"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
)

type ActivityParticipantOutput struct {
	UserID             uuid.UUID  `json:"user_id"`
	DisplayName        string     `json:"display_name"`
	AvatarURL          *string    `json:"avatar_url"`
	AvatarURLExpiresAt *time.Time `json:"avatar_url_expires_at"`
}

type ActivityParticipantsPageOutput struct {
	Items   []ActivityParticipantOutput `json:"items"`
	Limit   int                         `json:"limit"`
	Offset  int                         `json:"offset"`
	HasMore bool                        `json:"has_more"`
}

func newActivityParticipantsOutput(result activities_service.ActivityParticipantsResult) ActivityParticipantsPageOutput {
	items := make([]ActivityParticipantOutput, len(result.Items))
	for i, item := range result.Items {
		items[i] = ActivityParticipantOutput{
			UserID:             item.UserID,
			DisplayName:        item.DisplayName,
			AvatarURL:          item.AvatarURL,
			AvatarURLExpiresAt: item.AvatarURLExpiresAt,
		}
	}
	return ActivityParticipantsPageOutput{Items: items, Limit: result.Limit, Offset: result.Offset, HasMore: result.HasMore}
}
