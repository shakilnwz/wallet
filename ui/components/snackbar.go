package components

import (
	"image"
	"time"

	"gioui.org/font"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/ui/theme"
)

type snackbarItem struct {
	msg      string
	isError  bool
	duration time.Duration
	action   string
	onAction func()
}

// Snackbar shows queued short notifications above the bottom navigation bar,
// optionally with one action (e.g. Undo). It hides itself after its duration.
type Snackbar struct {
	queue    []snackbarItem
	until    time.Time
	btn      widget.Clickable
	closeBtn widget.Clickable
	anim     *FloatAnim
}

func (s *Snackbar) ensureAnim() {
	if s.anim == nil {
		s.anim = NewFloatAnim(0, 180*time.Millisecond)
	}
}

// Show queues msg for d. action and onAction may be empty/nil.
func (s *Snackbar) Show(msg string, isError bool, d time.Duration, action string, onAction func()) {
	if msg == "" {
		return
	}
	if d <= 0 {
		d = 3 * time.Second
	}
	const maxQueue = 4
	item := snackbarItem{
		msg:      msg,
		isError:  isError,
		duration: d,
		action:   action,
		onAction: onAction,
	}
	if len(s.queue) == 0 {
		s.until = time.Now().Add(d)
		s.ensureAnim()
		s.anim.SetTarget(1.0)
	} else if len(s.queue) >= maxQueue {
		// Drop the oldest non-current queued item if saturated.
		s.queue = append(s.queue[:1], s.queue[2:]...)
	}
	s.queue = append(s.queue, item)
}

// Len returns the number of queued messages including the active one.
func (s *Snackbar) Len() int {
	return len(s.queue)
}

func (s *Snackbar) advance(now time.Time) {
	if len(s.queue) == 0 {
		return
	}
	s.queue = s.queue[1:]
	if len(s.queue) > 0 {
		s.until = now.Add(s.queue[0].duration)
		s.ensureAnim()
		s.anim.Value = 0
		s.anim.SetTarget(1.0)
	} else {
		s.until = time.Time{}
		s.ensureAnim()
		s.anim.SetTarget(0)
	}
}

func (s *Snackbar) Layout(gtx layout.Context, th *theme.Theme) layout.Dimensions {
	if len(s.queue) == 0 {
		return layout.Dimensions{}
	}

	now := gtx.Now
	if now.IsZero() {
		now = time.Now()
	}

	if !now.Before(s.until) {
		s.advance(now)
		if len(s.queue) == 0 {
			return layout.Dimensions{}
		}
		gtx.Execute(op.InvalidateCmd{})
	}

	if s.btn.Clicked(gtx) {
		f := s.queue[0].onAction
		s.advance(now)
		if f != nil {
			f()
		}
		gtx.Execute(op.InvalidateCmd{})
		if len(s.queue) == 0 {
			return layout.Dimensions{}
		}
	}

	if s.closeBtn.Clicked(gtx) {
		s.advance(now)
		gtx.Execute(op.InvalidateCmd{})
		if len(s.queue) == 0 {
			return layout.Dimensions{}
		}
	}

	s.ensureAnim()
	progress := EaseOutCubic(s.anim.Update(gtx))
	gtx.Execute(op.InvalidateCmd{At: s.until})

	item := s.queue[0]
	bg := theme.ColorSurfaceElevated
	border := theme.ColorBorder
	if item.isError {
		border = theme.ColorExpense
	}

	slideY := int(float32(gtx.Dp(unit.Dp(16))) * (1.0 - progress))
	trans := op.Offset(image.Pt(0, slideY)).Push(gtx.Ops)
	defer trans.Pop()

	return theme.CardBordered(gtx, bg, border, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(10), Bottom: unit.Dp(10), Left: unit.Dp(14), Right: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if !item.isError {
						return layout.Dimensions{}
					}
					return layout.Inset{Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						return theme.Card(gtx, theme.ColorExpense, unit.Dp(4), func(gtx layout.Context) layout.Dimensions {
							px := gtx.Dp(unit.Dp(8))
							return layout.Dimensions{Size: image.Pt(px, px)}
						})
					})
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					lbl := material.Body2(th.Theme, item.msg)
					lbl.Color = theme.ColorTextPrimary
					lbl.TextSize = unit.Sp(13)
					return lbl.Layout(gtx)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if item.action == "" {
						return layout.Dimensions{}
					}
					return layout.Inset{Left: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						btn := material.Button(th.Theme, &s.btn, item.action)
						btn.Background = theme.ColorPrimarySoft
						btn.Color = theme.ColorPrimary
						btn.Font.Weight = font.SemiBold
						btn.CornerRadius = unit.Dp(8)
						btn.TextSize = unit.Sp(13)
						btn.Inset = layout.Inset{Top: unit.Dp(6), Bottom: unit.Dp(6), Left: unit.Dp(10), Right: unit.Dp(10)}
						return btn.Layout(gtx)
					})
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return layout.Inset{Left: unit.Dp(6)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						btn := material.IconButton(th.Theme, &s.closeBtn, theme.IconClear, "Dismiss")
						btn.Background = theme.ColorSurface
						btn.Color = theme.ColorTextMuted
						btn.Size = unit.Dp(14)
						btn.Inset = layout.UniformInset(unit.Dp(6))
						return btn.Layout(gtx)
					})
				}),
			)
		})
	})
}
