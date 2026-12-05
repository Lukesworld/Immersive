package policy

import "testing"

func TestAllFlags(t *testing.T) {
	for f := int64(0); f < 256; f++ {
		want := int64(0)
		if f&3 == 3 && f&60 == 0 {
			want = 1
			if f&64 != 0 && f&128 == 0 {
				want = 3
			}
		}
		if got := Evaluate(f); got != want {
			t.Errorf("flags=%d: got %d want %d", f, got, want)
		}
	}
	for _, f := range []int64{-1, 256, 259, 1<<62} {
		if Evaluate(f) != 0 {
			t.Errorf("unknown flags accepted: %d", f)
		}
	}
}
