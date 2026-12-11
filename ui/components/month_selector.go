package components

import (
	"slices"
	"time"

	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/ui/theme"
)

type MonthSelector struct {
	PrevBtn   widget.Clickable
	NextBtn   widget.Clickable
	ToggleBtn widget.Clickable

	lastSpecificMonth string
}

// NavigableMonths returns a deduplicated descending list combining the current
// month and any months present in the database so stepping works even on an
// empty current month.
func NavigableMonths(availableMonths []string, currentMonth string) []string {
	seen := make(map[string]struct{}, len(availableMonths)+1)
	out := make([]string, 0, len(availableMonths)+1)
	for _, m := range availableMonths {
		if m == "" || m == "all" {
			continue
		}
		if _, ok := seen[m]; !ok {
			seen[m] = struct{}{}
			out = append(out, m)
		}
	}
	if currentMonth != "" && currentMonth != "all" {
		if _, ok := seen[currentMonth]; !ok {
			out = append(out, currentMonth)
		}
	}
	slices.Sort(out)
	slices.Reverse(out)
	return out
}

// PrevMonth returns the nearest older month in navigableMonths, or "" if none.
func PrevMonth(selected string, navigableMonths []string) string {
	if selected == "" || selected == "all" {
		return ""
	}
	for _, m := range navigableMonths {
		if m < selected {
			return m
		}
	}
	return ""
}

// NextMonth returns the nearest newer month in navigableMonths, or "" if none.
func NextMonth(selected string, navigableMonths []string) string {
	if selected == "" || selected == "all" {
		return ""
	}
	for i := len(navigableMonths) - 1; i >= 0; i-- {
		if navigableMonths[i] > selected {
			return navigableMonths[i]
		}
	}
	return ""
}

func (m *MonthSelector) HandleNav(
	selectedMonth string,
	availableMonths []string,
	currentMonth string,
) (prevTarget, nextTarget, toggleTarget string) {
	if currentMonth == "" {
		currentMonth = time.Now().Format("2006-01")
	}
	if selectedMonth != "" && selectedMonth != "all" {
		m.lastSpecificMonth = selectedMonth
	}

	nav := NavigableMonths(availableMonths, currentMonth)
	prevTarget = PrevMonth(selectedMonth, nav)
	nextTarget = NextMonth(selectedMonth, nav)

	if selectedMonth == "all" {
		if m.lastSpecificMonth != "" {
			toggleTarget = m.lastSpecificMonth
		} else if len(nav) > 0 {
			toggleTarget = nav[0]
		}
	} else {
		toggleTarget = "all"
	}
	return prevTarget, nextTarget, toggleTarget
}

func (m *MonthSelector) Layout(
	gtx layout.Context,
	th *theme.Theme,
	selectedMonth string,
	availableMonths []string,
	onSelectMonth func(string),
) layout.Dimensions {
	prevTarget, nextTarget, toggleTarget := m.HandleNav(selectedMonth, availableMonths, "")

	changed := false
	if m.PrevBtn.Clicked(gtx) && prevTarget != "" && onSelectMonth != nil {
		onSelectMonth(prevTarget)
		changed = true
	}
	if m.NextBtn.Clicked(gtx) && nextTarget != "" && onSelectMonth != nil {
		onSelectMonth(nextTarget)
		changed = true
	}
	if m.ToggleBtn.Clicked(gtx) && toggleTarget != "" && onSelectMonth != nil {
		onSelectMonth(toggleTarget)
		changed = true
	}
	if changed {
		gtx.Execute(op.InvalidateCmd{})
	}

	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	return layout.Inset{
		Left:   theme.Gutter,
		Right:  theme.Gutter,
		Bottom: theme.CardGap,
	}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(14), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{
				Top:    unit.Dp(4),
				Bottom: unit.Dp(4),
				Left:   unit.Dp(6),
				Right:  unit.Dp(6),
			}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{
					Axis:      layout.Horizontal,
					Alignment: layout.Middle,
					Spacing:   layout.SpaceBetween,
				}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return m.layoutArrowBtn(gtx, th, &m.PrevBtn, theme.IconChevronLeft, "Previous Month", prevTarget != "")
					}),

					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							return material.Clickable(gtx, &m.ToggleBtn, func(gtx layout.Context) layout.Dimensions {
								return layout.Inset{Top: unit.Dp(6), Bottom: unit.Dp(6), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
									return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
										layout.Rigid(func(gtx layout.Context) layout.Dimensions {
											lbl := theme.MediumLabel(th, unit.Sp(14), theme.ColorTextPrimary, theme.FormatMonthDisplay(selectedMonth))
											return lbl.Layout(gtx)
										}),
										layout.Rigid(func(gtx layout.Context) layout.Dimensions {
											hint := "Tap for All Time"
											if selectedMonth == "all" {
												hint = "Tap for Monthly View"
											}
											sub := material.Caption(th.Theme, hint)
											sub.Color = theme.ColorTextDim
											sub.TextSize = unit.Sp(10)
											return sub.Layout(gtx)
										}),
									)
								})
							})
						})
					}),

					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return m.layoutArrowBtn(gtx, th, &m.NextBtn, theme.IconChevronRight, "Next Month", nextTarget != "")
					}),
				)
			})
		})
	})
}

func (m *MonthSelector) layoutArrowBtn(
	gtx layout.Context,
	th *theme.Theme,
	click *widget.Clickable,
	ic *widget.Icon,
	desc string,
	enabled bool,
) layout.Dimensions {
	if !enabled {
		gtx = gtx.Disabled()
	}
	btn := material.IconButton(th.Theme, click, ic, desc)
	btn.Background = theme.ColorSurfaceElevated
	btn.Color = theme.ColorTextPrimary
	if !enabled {
		btn.Background = theme.ColorSurface
		btn.Color = theme.ColorTextDim
	}
	btn.Size = unit.Dp(20)
	btn.Inset = layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(12), Right: unit.Dp(12)}
	return btn.Layout(gtx)
}
