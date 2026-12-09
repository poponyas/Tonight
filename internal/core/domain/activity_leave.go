package domain

type LeaveActivityData struct {
	Activity Activity

	CurrentRegistration *Registration
	ConfirmedCount      int64

	WaitlistHead           *Registration
	WaitlistHeadUserActive bool
	WaitlistHeadSchedule   []ActivityInterval
}
