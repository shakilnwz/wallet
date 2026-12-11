package components

import (
	"fmt"
	"image/color"
	"strings"

	"gioui.org/font"
	"gioui.org/io/key"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/ui/theme"
)

type LedgerFilter struct {
	SearchEditor    widget.Editor
	ClearSearchBtn  widget.Clickable
	ToggleFilterBtn widget.Clickable
	ResetFiltersBtn widget.Clickable

	TypeAllBtn     widget.Clickable
	TypeExpenseBtn widget.Clickable
	TypeIncomeBtn  widget.Clickable

	AccAllBtn  widget.Clickable
	AccBankBtn widget.Clickable
	AccCashBtn widget.Clickable

	ShowFilters  bool
	focusPending bool
	lastQuery    string
}

func (f *LedgerFilter) FocusSearch() {
	f.focusPending = true
}

func (f *LedgerFilter) SetSearch(q string) {
	f.SearchEditor.SetText(q)
	f.lastQuery = q
}

func (f *LedgerFilter) Layout(
	gtx layout.Context,
	th *theme.Theme,
	txCount int,
	netPaisa int64,
	typeFilter string,
	accountFilter string,
	onSearchChange func(string),
	onTypeChange func(string),
	onAccountChange func(string),
	onReset func(),
) layout.Dimensions {
	f.SearchEditor.SingleLine = true
	f.SearchEditor.Submit = true

	if f.focusPending {
		f.focusPending = false
		gtx.Execute(key.FocusCmd{Tag: &f.SearchEditor})
	}

	changed := false
	for {
		_, ok := f.SearchEditor.Update(gtx)
		if !ok {
			break
		}
	}
	curQuery := f.SearchEditor.Text()
	if curQuery != f.lastQuery {
		f.lastQuery = curQuery
		if onSearchChange != nil {
			onSearchChange(strings.TrimSpace(curQuery))
		}
		changed = true
	}

	if f.ClearSearchBtn.Clicked(gtx) {
		f.SearchEditor.SetText("")
		f.lastQuery = ""
		if onSearchChange != nil {
			onSearchChange("")
		}
		changed = true
	}

	if f.ToggleFilterBtn.Clicked(gtx) {
		f.ShowFilters = !f.ShowFilters
		changed = true
	}

	if f.ResetFiltersBtn.Clicked(gtx) {
		f.SearchEditor.SetText("")
		f.lastQuery = ""
		if onReset != nil {
			onReset()
		}
		changed = true
	}

	if f.TypeAllBtn.Clicked(gtx) && typeFilter != "" && onTypeChange != nil {
		onTypeChange("")
		changed = true
	}
	if f.TypeExpenseBtn.Clicked(gtx) && typeFilter != string(models.TypeExpense) && onTypeChange != nil {
		onTypeChange(string(models.TypeExpense))
		changed = true
	}
	if f.TypeIncomeBtn.Clicked(gtx) && typeFilter != string(models.TypeIncome) && onTypeChange != nil {
		onTypeChange(string(models.TypeIncome))
		changed = true
	}

	if f.AccAllBtn.Clicked(gtx) && accountFilter != "" && onAccountChange != nil {
		onAccountChange("")
		changed = true
	}
	if f.AccBankBtn.Clicked(gtx) && accountFilter != string(models.AccountBank) && onAccountChange != nil {
		onAccountChange(string(models.AccountBank))
		changed = true
	}
	if f.AccCashBtn.Clicked(gtx) && accountFilter != string(models.AccountCash) && onAccountChange != nil {
		onAccountChange(string(models.AccountCash))
		changed = true
	}

	if changed {
		gtx.Execute(op.InvalidateCmd{})
	}

	hasFilters := strings.TrimSpace(curQuery) != "" || typeFilter != "" || accountFilter != ""
	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	return layout.Inset{
		Left:   theme.Gutter,
		Right:  theme.Gutter,
		Bottom: unit.Dp(10),
	}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
			// Search Bar + Filter Drawer Toggle
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				borderCol := theme.ColorBorder
				if gtx.Focused(&f.SearchEditor) {
					borderCol = theme.ColorPrimary
				}
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return theme.CardBordered(gtx, theme.ColorSurface, borderCol, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
							return layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(12), Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
								gtx.Constraints.Min.X = gtx.Constraints.Max.X
								return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										return layout.Inset{Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
											return theme.LayoutIcon(gtx, theme.IconSearch, theme.ColorTextMuted, unit.Dp(18))
										})
									}),
									layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
										ed := material.Editor(th.Theme, &f.SearchEditor, "Search payee, category, notes...")
										ed.Color = theme.ColorTextPrimary
										ed.HintColor = theme.ColorTextDim
										ed.TextSize = unit.Sp(13)
										return ed.Layout(gtx)
									}),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										if curQuery == "" {
											return layout.Dimensions{}
										}
										btn := material.IconButton(th.Theme, &f.ClearSearchBtn, theme.IconClear, "Clear Search")
										btn.Background = theme.ColorSurfaceElevated
										btn.Color = theme.ColorTextMuted
										btn.Size = unit.Dp(14)
										btn.Inset = layout.UniformInset(unit.Dp(5))
										return btn.Layout(gtx)
									}),
								)
							})
						})
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						btnBg := theme.ColorSurface
						btnCol := theme.ColorTextMuted
						if f.ShowFilters || typeFilter != "" || accountFilter != "" {
							btnBg = theme.ColorPrimarySoft
							btnCol = theme.ColorPrimary
						}
						btn := material.IconButton(th.Theme, &f.ToggleFilterBtn, theme.IconFilter, "Filters")
						btn.Background = btnBg
						btn.Color = btnCol
						btn.Size = unit.Dp(20)
						btn.Inset = layout.UniformInset(unit.Dp(10))
						return btn.Layout(gtx)
					}),
				)
			}),

			// Collapsible Type & Account Filter Chips
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				if !f.ShowFilters {
					return layout.Dimensions{}
				}
				return layout.Inset{Top: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints.Min.X = gtx.Constraints.Max.X
					return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
						return layout.UniformInset(unit.Dp(10)).Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
										layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
											return f.filterChip(gtx, th, &f.TypeAllBtn, "All Types", typeFilter == "", theme.ColorPrimary)
										}),
										layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
										layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
											return f.filterChip(gtx, th, &f.TypeExpenseBtn, "Expense", typeFilter == string(models.TypeExpense), theme.ColorExpense)
										}),
										layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
										layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
											return f.filterChip(gtx, th, &f.TypeIncomeBtn, "Income", typeFilter == string(models.TypeIncome), theme.ColorIncome)
										}),
									)
								}),
								layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
										layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
											return f.filterChip(gtx, th, &f.AccAllBtn, "All Accounts", accountFilter == "", theme.ColorPrimary)
										}),
										layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
										layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
											return f.filterChip(gtx, th, &f.AccBankBtn, "Bank / MFS", accountFilter == string(models.AccountBank), theme.ColorPrimary)
										}),
										layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
										layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
											return f.filterChip(gtx, th, &f.AccCashBtn, "Cash", accountFilter == string(models.AccountCash), theme.ColorIncome)
										}),
									)
								}),
							)
						})
					})
				})
			}),

			// Count + Net Summary Bar
			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Inset{Top: unit.Dp(8), Left: unit.Dp(2), Right: unit.Dp(2)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints.Min.X = gtx.Constraints.Max.X
					return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							word := "entries"
							if txCount == 1 {
								word = "entry"
							}
							prefix := ""
							if netPaisa > 0 {
								prefix = "+"
							}
							txt := fmt.Sprintf("%d %s · Net %s%s", txCount, word, prefix, theme.FormatCurrency(netPaisa))
							lbl := material.Caption(th.Theme, txt)
							lbl.Color = theme.ColorTextMuted
							lbl.TextSize = unit.Sp(11)
							return lbl.Layout(gtx)
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							if !hasFilters {
								return layout.Dimensions{}
							}
							return material.Clickable(gtx, &f.ResetFiltersBtn, func(gtx layout.Context) layout.Dimensions {
								lbl := theme.MediumLabel(th, unit.Sp(11), theme.ColorPrimary, "Reset filters")
								return lbl.Layout(gtx)
							})
						}),
					)
				})
			}),
		)
	})
}

func (f *LedgerFilter) filterChip(
	gtx layout.Context,
	th *theme.Theme,
	click *widget.Clickable,
	label string,
	active bool,
	activeCol color.NRGBA,
) layout.Dimensions {
	btn := material.Button(th.Theme, click, label)
	btn.Background = theme.ColorSurfaceElevated
	btn.Color = theme.ColorTextMuted
	if active {
		btn.Background = activeCol
		btn.Color = theme.ColorTextPrimary
		btn.Font.Weight = font.Medium
	}
	btn.CornerRadius = unit.Dp(8)
	btn.TextSize = unit.Sp(11)
	btn.Inset = layout.Inset{Top: unit.Dp(7), Bottom: unit.Dp(7), Left: unit.Dp(4), Right: unit.Dp(4)}
	return btn.Layout(gtx)
}
