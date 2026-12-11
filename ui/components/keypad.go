package components

import (
	"image/color"
	"strconv"
	"strings"

	"gioui.org/font"
	"gioui.org/io/event"
	"gioui.org/io/key"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/money"
	"github.com/shakilnwz/wallet/ui/theme"
)

type Keypad struct {
	DigitBtns    [10]widget.Clickable // 0-9
	DotBtn       widget.Clickable
	BkspBtn      widget.Clickable
	ClearBtn     widget.Clickable
	QuickAddBtns [4]widget.Clickable // +100, +500, +1000, +5000
}

// ApplyDigit appends a digit (0-9) if valid and within 2 decimal places.
func (k *Keypad) ApplyDigit(currentVal string, digit int) (string, bool) {
	if digit < 0 || digit > 9 {
		return currentVal, false
	}
	if _, frac, ok := strings.Cut(currentVal, "."); ok && len(frac) >= 2 {
		return currentVal, false
	}
	newVal := currentVal
	if newVal == "0" {
		newVal = strconv.Itoa(digit)
	} else {
		newVal += strconv.Itoa(digit)
	}
	if _, err := money.Parse(newVal); err != nil {
		return currentVal, false
	}
	return newVal, true
}

// ApplyDot appends a decimal separator if not already present.
func (k *Keypad) ApplyDot(currentVal string) (string, bool) {
	if strings.Contains(currentVal, ".") {
		return currentVal, false
	}
	if currentVal == "" {
		return "0.", true
	}
	return currentVal + ".", true
}

// ApplyBackspace removes the last character from currentVal.
func (k *Keypad) ApplyBackspace(currentVal string) (string, bool) {
	if len(currentVal) == 0 {
		return currentVal, false
	}
	return currentVal[:len(currentVal)-1], true
}

// ApplyQuickAdd adds taka (in whole BDT) to the current input value.
func (k *Keypad) ApplyQuickAdd(currentVal string, taka int64) (string, bool) {
	cur, _ := money.Parse(currentVal)
	next := cur + taka*100
	if next < 0 {
		return currentVal, false
	}
	return money.ToInput(next), true
}

var keypadKeyFilters = []event.Filter{
	key.Filter{Name: "0"}, key.Filter{Name: "1"}, key.Filter{Name: "2"}, key.Filter{Name: "3"}, key.Filter{Name: "4"},
	key.Filter{Name: "5"}, key.Filter{Name: "6"}, key.Filter{Name: "7"}, key.Filter{Name: "8"}, key.Filter{Name: "9"},
	key.Filter{Name: "."},
	key.Filter{Name: key.NameDeleteBackward},
	key.Filter{Name: key.NameDeleteForward},
	key.Filter{Name: "C"},
}

func (k *Keypad) Layout(
	gtx layout.Context,
	th *theme.Theme,
	currentVal string,
	acceptKeys bool,
	onValChange func(string),
) layout.Dimensions {
	changed := false
	emit := func(next string, ok bool) {
		if !ok {
			return
		}
		currentVal = next
		changed = true
		if onValChange != nil {
			onValChange(next)
		}
	}

	if acceptKeys {
		for {
			ev, ok := gtx.Event(keypadKeyFilters...)
			if !ok {
				break
			}
			e, ok := ev.(key.Event)
			if !ok || e.State != key.Press || e.Modifiers != 0 {
				continue
			}
			switch e.Name {
			case "0", "1", "2", "3", "4", "5", "6", "7", "8", "9":
				d := int(e.Name[0] - '0')
				emit(k.ApplyDigit(currentVal, d))
			case ".":
				emit(k.ApplyDot(currentVal))
			case key.NameDeleteBackward, key.NameDeleteForward:
				emit(k.ApplyBackspace(currentVal))
			case "C":
				if currentVal != "" {
					emit("", true)
				}
			}
		}
	}

	for i := 0; i <= 9; i++ {
		if k.DigitBtns[i].Clicked(gtx) {
			emit(k.ApplyDigit(currentVal, i))
		}
	}
	if k.DotBtn.Clicked(gtx) {
		emit(k.ApplyDot(currentVal))
	}
	if k.BkspBtn.Clicked(gtx) {
		emit(k.ApplyBackspace(currentVal))
	}
	if k.ClearBtn.Clicked(gtx) && currentVal != "" {
		emit("", true)
	}

	quickAmts := []int64{100, 500, 1000, 5000}
	for i, amt := range quickAmts {
		if k.QuickAddBtns[i].Clicked(gtx) {
			emit(k.ApplyQuickAdd(currentVal, amt))
		}
	}

	if changed {
		gtx.Execute(op.InvalidateCmd{})
	}

	const gapDp = unit.Dp(8)

	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		// Quick Increment Chips + Clear
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Inset{Bottom: gapDp}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					k.layoutQuickBtn(gtx, th, &k.QuickAddBtns[0], "+100", theme.ColorTextMuted),
					layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
					k.layoutQuickBtn(gtx, th, &k.QuickAddBtns[1], "+500", theme.ColorTextMuted),
					layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
					k.layoutQuickBtn(gtx, th, &k.QuickAddBtns[2], "+1k", theme.ColorTextMuted),
					layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
					k.layoutQuickBtn(gtx, th, &k.QuickAddBtns[3], "+5k", theme.ColorTextMuted),
					layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
					k.layoutQuickBtn(gtx, th, &k.ClearBtn, "AC", theme.ColorExpense),
				)
			})
		}),

		// Row 1 (1, 2, 3)
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				k.layoutDigitBtn(gtx, th, 1),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				k.layoutDigitBtn(gtx, th, 2),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				k.layoutDigitBtn(gtx, th, 3),
			)
		}),
		layout.Rigid(layout.Spacer{Height: gapDp}.Layout),

		// Row 2 (4, 5, 6)
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				k.layoutDigitBtn(gtx, th, 4),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				k.layoutDigitBtn(gtx, th, 5),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				k.layoutDigitBtn(gtx, th, 6),
			)
		}),
		layout.Rigid(layout.Spacer{Height: gapDp}.Layout),

		// Row 3 (7, 8, 9)
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				k.layoutDigitBtn(gtx, th, 7),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				k.layoutDigitBtn(gtx, th, 8),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				k.layoutDigitBtn(gtx, th, 9),
			)
		}),
		layout.Rigid(layout.Spacer{Height: gapDp}.Layout),

		// Row 4 (., 0, DEL)
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					btn := material.Button(th.Theme, &k.DotBtn, ".")
					btn.Background = theme.ColorSurfaceElevated
					btn.Color = theme.ColorTextPrimary
					btn.Font.Weight = font.Bold
					btn.TextSize = unit.Sp(20)
					btn.CornerRadius = unit.Dp(12)
					btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12)}
					return btn.Layout(gtx)
				}),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				k.layoutDigitBtn(gtx, th, 0),
				layout.Rigid(layout.Spacer{Width: gapDp}.Layout),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					btn := material.Button(th.Theme, &k.BkspBtn, "DEL")
					btn.Background = theme.ColorSurfaceElevated
					btn.Color = theme.ColorExpense
					btn.Font.Weight = font.SemiBold
					btn.TextSize = unit.Sp(13)
					btn.CornerRadius = unit.Dp(12)
					btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12)}
					return btn.Layout(gtx)
				}),
			)
		}),
	)
}

func (k *Keypad) layoutDigitBtn(gtx layout.Context, th *theme.Theme, digit int) layout.FlexChild {
	return layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
		btn := material.Button(th.Theme, &k.DigitBtns[digit], strconv.Itoa(digit))
		btn.Background = theme.ColorSurfaceElevated
		btn.Color = theme.ColorTextPrimary
		btn.Font.Weight = font.SemiBold
		btn.TextSize = unit.Sp(19)
		btn.CornerRadius = unit.Dp(12)
		btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12)}
		return btn.Layout(gtx)
	})
}

func (k *Keypad) layoutQuickBtn(
	gtx layout.Context,
	th *theme.Theme,
	click *widget.Clickable,
	text string,
	col color.NRGBA,
) layout.FlexChild {
	return layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
		btn := material.Button(th.Theme, click, text)
		btn.Background = theme.ColorSurfaceElevated
		btn.Color = col
		btn.Font.Weight = font.Medium
		btn.TextSize = unit.Sp(11)
		btn.CornerRadius = unit.Dp(10)
		btn.Inset = layout.Inset{Top: unit.Dp(9), Bottom: unit.Dp(9)}
		return btn.Layout(gtx)
	})
}
