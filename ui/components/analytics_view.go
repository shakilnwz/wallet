package components

import (
	"fmt"
	"image"
	"image/color"

	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/clip"
	"gioui.org/op/paint"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/ui/theme"
)

type AnalyticsView struct {
	List layout.List

	ShowIncome     bool
	ExpenseTabBtn  widget.Clickable
	IncomeTabBtn   widget.Clickable
	catClickables  map[string]*widget.Clickable
}

func (a *AnalyticsView) catBtn(cat string) *widget.Clickable {
	if a.catClickables == nil {
		a.catClickables = make(map[string]*widget.Clickable)
	}
	c, ok := a.catClickables[cat]
	if !ok {
		c = &widget.Clickable{}
		a.catClickables[cat] = c
	}
	return c
}

func (a *AnalyticsView) Layout(
	gtx layout.Context,
	th *theme.Theme,
	summary *models.MonthlySummary,
	overall *models.AccountSummary,
	onSelectCategory func(cat string, typ models.TransactionType),
) layout.Dimensions {
	if summary == nil {
		summary = &models.MonthlySummary{}
	}
	if overall == nil {
		overall = &models.AccountSummary{}
	}

	if a.ExpenseTabBtn.Clicked(gtx) && a.ShowIncome {
		a.ShowIncome = false
		gtx.Execute(op.InvalidateCmd{})
	}
	if a.IncomeTabBtn.Clicked(gtx) && !a.ShowIncome {
		a.ShowIncome = true
		gtx.Execute(op.InvalidateCmd{})
	}

	gtx.Constraints.Min.X = gtx.Constraints.Max.X
	a.List.Axis = layout.Vertical

	var pendingCat string
	pendingType := models.TypeExpense
	if a.ShowIncome {
		pendingType = models.TypeIncome
	}

	dims := layout.Inset{Left: theme.Gutter, Right: theme.Gutter}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return a.List.Layout(gtx, 3, func(gtx layout.Context, idx int) layout.Dimensions {
			switch idx {
			case 0:
				return a.layoutCashflowCard(gtx, th, summary)
			case 1:
				return a.layoutCategoryCard(gtx, th, summary, &pendingCat)
			default:
				return a.layoutHoldingsCard(gtx, th, overall)
			}
		})
	})

	if pendingCat != "" && onSelectCategory != nil {
		onSelectCategory(pendingCat, pendingType)
		gtx.Execute(op.InvalidateCmd{})
	}

	return dims
}

func (a *AnalyticsView) layoutCashflowCard(gtx layout.Context, th *theme.Theme, summary *models.MonthlySummary) layout.Dimensions {
	var savingsRate float64
	if summary.Income > 0 {
		savingsRate = float64(summary.Income-summary.Expense) / float64(summary.Income) * 100
	}

	incomeShare := 0.5
	totalFlow := summary.Income + summary.Expense
	if totalFlow > 0 {
		incomeShare = float64(summary.Income) / float64(totalFlow)
	}

	return layout.Inset{Bottom: theme.CardGap}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "Cashflow Overview").Layout(gtx)
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								if summary.Income <= 0 {
									return layout.Dimensions{}
								}
								col := theme.ColorIncome
								bg := theme.ColorIncomeSoft
								if savingsRate < 0 {
									col = theme.ColorExpense
									bg = theme.ColorExpenseSoft
								}
								return theme.Card(gtx, bg, unit.Dp(8), func(gtx layout.Context) layout.Dimensions {
									return layout.Inset{Top: unit.Dp(4), Bottom: unit.Dp(4), Left: unit.Dp(8), Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
										return theme.MediumLabel(th, unit.Sp(11), col, fmt.Sprintf("Saved %.1f%%", savingsRate)).Layout(gtx)
									})
								})
							}),
						)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return a.statPill(gtx, th, "Income", theme.FormatCurrency(summary.Income), theme.ColorIncome)
							}),
							layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return a.statPill(gtx, th, "Expense", theme.FormatCurrency(summary.Expense), theme.ColorExpense)
							}),
							layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								netCol := theme.ColorIncome
								if summary.Balance < 0 {
									netCol = theme.ColorExpense
								}
								return a.statPill(gtx, th, "Net", theme.FormatCurrency(summary.Balance), netCol)
							}),
						)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if totalFlow == 0 {
							return layout.Dimensions{}
						}
						return layoutRatioBar(gtx, incomeShare, theme.ColorIncome, theme.ColorExpense)
					}),
				)
			})
		})
	})
}

func (a *AnalyticsView) statPill(gtx layout.Context, th *theme.Theme, title, val string, valCol color.NRGBA) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X
	return theme.CardBordered(gtx, theme.ColorSurfaceElevated, theme.ColorBorder, unit.Dp(10), func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(8), Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					lbl := material.Caption(th.Theme, title)
					lbl.Color = theme.ColorTextMuted
					lbl.TextSize = unit.Sp(10)
					return lbl.Layout(gtx)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(2)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					lbl := theme.BoldLabel(th, unit.Sp(12), valCol, val)
					lbl.MaxLines = 1
					return lbl.Layout(gtx)
				}),
			)
		})
	})
}

func (a *AnalyticsView) layoutCategoryCard(
	gtx layout.Context,
	th *theme.Theme,
	summary *models.MonthlySummary,
	pendingCat *string,
) layout.Dimensions {
	cats := summary.Categories
	emptyMsg := "No expense categories recorded for this period."
	if a.ShowIncome {
		cats = summary.IncomeCategories
		emptyMsg = "No income categories recorded for this period."
	}

	return layout.Inset{Bottom: theme.CardGap}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "By Category").Layout(gtx)
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										return theme.Pill(gtx, th, &a.ExpenseTabBtn, "Expense", !a.ShowIncome, theme.ColorExpense, unit.Sp(11))
									}),
									layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										return theme.Pill(gtx, th, &a.IncomeTabBtn, "Income", a.ShowIncome, theme.ColorIncome, unit.Sp(11))
									}),
								)
							}),
						)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if len(cats) == 0 {
							lbl := material.Caption(th.Theme, emptyMsg)
							lbl.Color = theme.ColorTextMuted
							lbl.TextSize = unit.Sp(12)
							return lbl.Layout(gtx)
						}

						var rows []layout.FlexChild
						for i, cat := range cats {
							item := cat
							barCol := theme.CategoryColor(i)
							if a.ShowIncome {
								barCol = theme.ColorIncome
								if i > 0 {
									barCol = theme.CategoryColor(i + 1)
								}
							}
							btn := a.catBtn(item.Category)
							if btn.Clicked(gtx) && *pendingCat == "" {
								*pendingCat = item.Category
							}
							rows = append(rows, layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								gtx.Constraints.Min.X = gtx.Constraints.Max.X
								return material.Clickable(gtx, btn, func(gtx layout.Context) layout.Dimensions {
									return layout.Inset{Top: unit.Dp(4), Bottom: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
										gtx.Constraints.Min.X = gtx.Constraints.Max.X
										return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												gtx.Constraints.Min.X = gtx.Constraints.Max.X
												return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
													layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
														l := theme.MediumLabel(th, unit.Sp(13), theme.ColorTextPrimary, item.Category)
														l.MaxLines = 1
														return l.Layout(gtx)
													}),
													layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
													layout.Rigid(func(gtx layout.Context) layout.Dimensions {
														valStr := fmt.Sprintf("%s (%.1f%%)", theme.FormatCurrency(item.Amount), item.Percentage)
														l := material.Body2(th.Theme, valStr)
														l.Color = theme.ColorTextMuted
														l.TextSize = unit.Sp(12)
														l.MaxLines = 1
														return l.Layout(gtx)
													}),
												)
											}),
											layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												return layoutProgressBar(gtx, item.Percentage/100.0, barCol)
											}),
										)
									})
								})
							}))
						}
						return layout.Flex{Axis: layout.Vertical}.Layout(gtx, rows...)
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if len(cats) == 0 {
							return layout.Dimensions{}
						}
						lbl := material.Caption(th.Theme, "Tap any category to filter transactions in Ledger")
						lbl.Color = theme.ColorTextDim
						lbl.TextSize = unit.Sp(10)
						return layout.Inset{Top: unit.Dp(4)}.Layout(gtx, lbl.Layout)
					}),
				)
			})
		})
	})
}

func (a *AnalyticsView) layoutHoldingsCard(gtx layout.Context, th *theme.Theme, overall *models.AccountSummary) layout.Dimensions {
	bankShare := 0.5
	absBank := overall.BankBalance
	if absBank < 0 {
		absBank = 0
	}
	absCash := overall.CashBalance
	if absCash < 0 {
		absCash = 0
	}
	if absBank+absCash > 0 {
		bankShare = float64(absBank) / float64(absBank+absCash)
	}

	return layout.Inset{Bottom: theme.BottomClearance}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "Account Holdings").Layout(gtx)
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								lbl := material.Caption(th.Theme, "All-Time")
								lbl.Color = theme.ColorTextMuted
								lbl.TextSize = unit.Sp(11)
								return lbl.Layout(gtx)
							}),
						)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Spacing: layout.SpaceBetween}.Layout(gtx,
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return a.holdingTile(gtx, th, "Bank / MFS", theme.FormatCurrency(overall.BankBalance), theme.ColorPrimary)
							}),
							layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return a.holdingTile(gtx, th, "Cash Holdings", theme.FormatCurrency(overall.CashBalance), theme.ColorIncome)
							}),
						)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if absBank+absCash == 0 {
							return layout.Dimensions{}
						}
						return layoutRatioBar(gtx, bankShare, theme.ColorPrimary, theme.ColorIncome)
					}),
				)
			})
		})
	})
}

func (a *AnalyticsView) holdingTile(gtx layout.Context, th *theme.Theme, label, value string, accent color.NRGBA) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X
	return theme.CardBordered(gtx, theme.ColorSurfaceElevated, theme.ColorBorder, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					t := theme.MediumLabel(th, unit.Sp(11), accent, label)
					return t.Layout(gtx)
				}),
				layout.Rigid(layout.Spacer{Height: unit.Dp(4)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					v := theme.BoldLabel(th, unit.Sp(15), theme.ColorTextPrimary, value)
					v.MaxLines = 1
					return v.Layout(gtx)
				}),
			)
		})
	})
}

func layoutProgressBar(gtx layout.Context, ratio float64, fillCol color.NRGBA) layout.Dimensions {
	if ratio < 0 {
		ratio = 0
	}
	if ratio > 1 {
		ratio = 1
	}
	barWidth := gtx.Constraints.Max.X
	filledWidth := int(float64(barWidth) * ratio)
	if filledWidth < 6 && ratio > 0 {
		filledWidth = 6
	}
	h := gtx.Dp(unit.Dp(6))

	rail := clip.RRect{
		Rect: image.Rect(0, 0, barWidth, h),
		SE:   h / 2, SW: h / 2, NW: h / 2, NE: h / 2,
	}
	paint.FillShape(gtx.Ops, theme.ColorSurfaceElevated, rail.Op(gtx.Ops))

	if filledWidth > 0 {
		fill := clip.RRect{
			Rect: image.Rect(0, 0, filledWidth, h),
			SE:   h / 2, SW: h / 2, NW: h / 2, NE: h / 2,
		}
		paint.FillShape(gtx.Ops, fillCol, fill.Op(gtx.Ops))
	}

	return layout.Dimensions{Size: image.Point{X: barWidth, Y: h}}
}

func layoutRatioBar(gtx layout.Context, leftRatio float64, leftCol, rightCol color.NRGBA) layout.Dimensions {
	if leftRatio < 0 {
		leftRatio = 0
	}
	if leftRatio > 1 {
		leftRatio = 1
	}
	barWidth := gtx.Constraints.Max.X
	leftWidth := int(float64(barWidth) * leftRatio)
	h := gtx.Dp(unit.Dp(6))

	full := clip.RRect{
		Rect: image.Rect(0, 0, barWidth, h),
		SE:   h / 2, SW: h / 2, NW: h / 2, NE: h / 2,
	}
	paint.FillShape(gtx.Ops, rightCol, full.Op(gtx.Ops))

	if leftWidth > 0 {
		left := clip.RRect{
			Rect: image.Rect(0, 0, leftWidth, h),
			SE:   h / 2, SW: h / 2, NW: h / 2, NE: h / 2,
		}
		paint.FillShape(gtx.Ops, leftCol, left.Op(gtx.Ops))
	}
	return layout.Dimensions{Size: image.Point{X: barWidth, Y: h}}
}
