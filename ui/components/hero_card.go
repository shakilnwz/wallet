package components

import (
	"fmt"
	"image/color"

	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/ui/theme"
)

type HeroCard struct {
	PrevMonthBtn widget.Clickable
	NextMonthBtn widget.Clickable
	ToggleAllBtn widget.Clickable
}

func (h *HeroCard) Layout(
	gtx layout.Context,
	th *theme.Theme,
	periodSummary *models.AccountSummary,
	overallSummary *models.AccountSummary,
	selectedMonth string,
	availableMonths []string,
	monthNav *MonthSelector,
	onSelectMonth func(string),
) layout.Dimensions {
	if periodSummary == nil {
		periodSummary = &models.AccountSummary{}
	}
	if overallSummary == nil {
		overallSummary = &models.AccountSummary{}
	}

	var prevTarget, nextTarget, toggleTarget string
	if monthNav != nil {
		prevTarget, nextTarget, toggleTarget = monthNav.HandleNav(selectedMonth, availableMonths, "")
	}
	changed := false
	if h.PrevMonthBtn.Clicked(gtx) && prevTarget != "" && onSelectMonth != nil {
		onSelectMonth(prevTarget)
		changed = true
	}
	if h.NextMonthBtn.Clicked(gtx) && nextTarget != "" && onSelectMonth != nil {
		onSelectMonth(nextTarget)
		changed = true
	}
	if h.ToggleAllBtn.Clicked(gtx) && toggleTarget != "" && onSelectMonth != nil {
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
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(20), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{
				Top:    unit.Dp(16),
				Bottom: unit.Dp(16),
				Left:   unit.Dp(18),
				Right:  unit.Dp(18),
			}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					// Header row: Interactive Month Pill + Balance Status Badge
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return h.layoutInlineMonth(gtx, th, selectedMonth, prevTarget != "", nextTarget != "")
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return h.layoutStatusBadge(gtx, th, overallSummary)
							}),
						)
					}),

					layout.Rigid(layout.Spacer{Height: unit.Dp(10)}.Layout),

					// Primary Balance Label + Figure
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						title := "NET CASHFLOW"
						if selectedMonth == "all" {
							title = "TOTAL NET BALANCE"
						}
						lbl := material.Caption(th.Theme, title)
						lbl.Color = theme.ColorTextMuted
						lbl.TextSize = unit.Sp(11)
						return lbl.Layout(gtx)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(2)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						val := theme.BoldLabel(th, unit.Sp(28), theme.ColorTextPrimary, theme.FormatCurrency(periodSummary.TotalBalance))
						val.MaxLines = 1
						return val.Layout(gtx)
					}),

					layout.Rigid(layout.Spacer{Height: unit.Dp(14)}.Layout),

					// Period Income vs Expense Split Row
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Spacing: layout.SpaceBetween}.Layout(gtx,
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return h.layoutFlowTile(gtx, th, "+ Income", theme.FormatCurrency(periodSummary.TotalIncome), theme.ColorIncome)
							}),
							layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return h.layoutFlowTile(gtx, th, "- Expense", theme.FormatCurrency(periodSummary.TotalExpense), theme.ColorExpense)
							}),
						)
					}),

					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),

					// All-Time Account Holdings Footer
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Spacing: layout.SpaceBetween, Alignment: layout.Middle}.Layout(gtx,
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								txt := fmt.Sprintf("Bank / MFS: %s", theme.FormatCurrency(overallSummary.BankBalance))
								lbl := theme.MediumLabel(th, unit.Sp(11), theme.ColorPrimary, txt)
								return lbl.Layout(gtx)
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								txt := fmt.Sprintf("Cash: %s", theme.FormatCurrency(overallSummary.CashBalance))
								lbl := theme.MediumLabel(th, unit.Sp(11), theme.ColorTextMuted, txt)
								return lbl.Layout(gtx)
							}),
						)
					}),
				)
			})
		})
	})
}

func (h *HeroCard) layoutInlineMonth(
	gtx layout.Context,
	th *theme.Theme,
	selectedMonth string,
	canPrev bool,
	canNext bool,
) layout.Dimensions {
	return theme.Card(gtx, theme.ColorSurfaceElevated, unit.Dp(10), func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(2), Bottom: unit.Dp(2), Left: unit.Dp(4), Right: unit.Dp(4)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return h.layoutSmallChevron(gtx, th, &h.PrevMonthBtn, theme.IconChevronLeft, "Previous Month", canPrev)
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return material.Clickable(gtx, &h.ToggleAllBtn, func(gtx layout.Context) layout.Dimensions {
						return layout.Inset{Top: unit.Dp(4), Bottom: unit.Dp(4), Left: unit.Dp(6), Right: unit.Dp(6)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							lbl := theme.MediumLabel(th, unit.Sp(12), theme.ColorTextPrimary, theme.FormatMonthDisplay(selectedMonth))
							return lbl.Layout(gtx)
						})
					})
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return h.layoutSmallChevron(gtx, th, &h.NextMonthBtn, theme.IconChevronRight, "Next Month", canNext)
				}),
			)
		})
	})
}

func (h *HeroCard) layoutSmallChevron(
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
	btn.Color = theme.ColorTextMuted
	if !enabled {
		btn.Color = theme.ColorTextDim
	}
	btn.Size = unit.Dp(16)
	btn.Inset = layout.UniformInset(unit.Dp(4))
	return btn.Layout(gtx)
}

func (h *HeroCard) layoutStatusBadge(gtx layout.Context, th *theme.Theme, overall *models.AccountSummary) layout.Dimensions {
	bg := theme.ColorIncomeSoft
	fg := theme.ColorIncome
	txt := "Balanced"
	if !overall.IsBalanced {
		bg = theme.ColorExpenseSoft
		fg = theme.ColorAmber
		txt = fmt.Sprintf("Diff %s", theme.FormatCurrency(overall.NeedBalancing))
	}
	return theme.Card(gtx, bg, unit.Dp(10), func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(4), Bottom: unit.Dp(4), Left: unit.Dp(8), Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					if !overall.IsBalanced {
						return layout.Dimensions{}
					}
					return layout.Inset{Right: unit.Dp(4)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						return theme.LayoutIcon(gtx, theme.IconCheckCircle, fg, unit.Dp(13))
					})
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					lbl := theme.MediumLabel(th, unit.Sp(11), fg, txt)
					return lbl.Layout(gtx)
				}),
			)
		})
	})
}

func (h *HeroCard) layoutFlowTile(gtx layout.Context, th *theme.Theme, label, value string, accent color.NRGBA) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X
	return theme.CardBordered(gtx, theme.ColorSurfaceElevated, theme.ColorBorder, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(10), Bottom: unit.Dp(10), Left: unit.Dp(12), Right: unit.Dp(12)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					t := theme.MediumLabel(th, unit.Sp(11), accent, label)
					return t.Layout(gtx)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(4)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					v := theme.BoldLabel(th, unit.Sp(15), accent, value)
					v.MaxLines = 1
					return v.Layout(gtx)
				}),
			)
		})
	})
}
