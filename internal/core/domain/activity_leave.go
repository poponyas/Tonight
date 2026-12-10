package domain

import "time"

type LeaveActivityData struct {
	Activity Activity

	CurrentRegistration *Registration
	ConfirmedCount      int64

	WaitlistHead           *Registration
	WaitlistHeadUserActive bool
	WaitlistHeadSchedule   []ActivityInterval
}

func (data LeaveActivityData) CanPromoteWaitlistHead(now time.Time) bool {
	if data.CurrentRegistration == nil || data.Activity.CancelledAt != nil ||
		data.WaitlistHead == nil || !data.WaitlistHeadUserActive || !data.Activity.StartsAt.After(now) {
		return false
	}
	confirmedAfterLeave := data.ConfirmedCount
	if data.CurrentRegistration.State == RegistrationConfirmed {
		confirmedAfterLeave--
	}
	if confirmedAfterLeave >= int64(data.Activity.Capacity) {
		return false
	}
	endsAt := data.Activity.StartsAt.Add(2 * time.Hour)
	if data.Activity.EndsAt != nil {
		endsAt = *data.Activity.EndsAt
	}
	for _, interval := range data.WaitlistHeadSchedule {
		intervalEndsAt := interval.StartsAt.Add(2 * time.Hour)
		if interval.EndsAt != nil {
			intervalEndsAt = *interval.EndsAt
		}
		if !data.Activity.StartsAt.After(intervalEndsAt) && !interval.StartsAt.After(endsAt) {
			return false
		}
	}
	return true
}
