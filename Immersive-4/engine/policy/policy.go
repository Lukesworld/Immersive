// Package policy implements an offline, deterministic orchestration policy.
package policy

const (
	active int64 = 1 << iota
	screenOn
	keyboard
	systemWindow
	locked
	excluded
	notificationEnabled
	powerSave
)

const (
	allowOverlay int64 = 1 << iota
	allowPulse
)

// Evaluate returns an action mask. Unknown flags fail closed.
// No package names, notification text, network or device identifiers enter Go.
func Evaluate(flags int64) int64 {
	if flags < 0 || flags & ^int64(255) != 0 {
		return 0
	}
	if flags & (active | screenOn) != active | screenOn {
		return 0
	}
	if flags & (keyboard | systemWindow | locked | excluded) != 0 {
		return 0
	}
	out := allowOverlay
	if flags & notificationEnabled != 0 && flags & powerSave == 0 {
		out |= allowPulse
	}
	return out
}
