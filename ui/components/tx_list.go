package components

import (
	"fmt"

	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/ui/theme"
)

type txRowState struct {
	row    widget.Clickable
	delete widget.Clickable
}

type txListItem struct {
	isHeader bool
	date     string
	dayNet   int64
	tx       models.Transaction
}

type TxList struct {
	List layout.List
	rows map[string]*txRowState
}

func (l *TxList) stateFor(id string) *txRowState {
	if l.rows == nil {
		l.rows = make(map[string]*txRowState)
	}
	st, ok := l.rows[id]
	if !ok {
		st = &txRowState{}
		l.rows[id] = st
	}
	return st
}

// buildTxListItems groups sorted transactions by date with daily net totals.
func buildTxListItems(transactions []models.Transaction) []txListItem {
	if len(transactions) == 0 {
		return nil
	}
	items := make([]txListItem, 0, len(transactions)+len(transactions)/2)
	curDate := ""
	headerIdx := -1
	for _, tx := range transactions {
		if tx.Date != curDate {
			curDate = tx.Date
			headerIdx = len(items)
			items = append(items, txListItem{
				isHeader: true,
				date:     curDate,
			})
		}
		if tx.Type == models.TypeIncome {
			items[headerIdx].dayNet += tx.Amount
		} else {
			items[headerIdx].dayNet -= tx.Amount
		}
		items = append(items, txListItem{tx: tx})
	}
	return items
}

func formatAccountLabel(acc models.AccountType) string {
	if acc == models.AccountBank {
		return "Bank / MFS"
	}
	return string(acc)
}

func (l *TxList) Layout(
	gtx layout.Context,
	th *theme.Theme,
	transactions []models.Transaction,
	emptyTitle string,
	emptyHint string,
	onEdit func(tx models.Transaction),
	onDelete func(tx models.Transaction),
) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	if len(transactions) == 0 {
		if emptyTitle == "" {
			emptyTitle = "No Transactions Found"
		}
		if emptyHint == "" {
			emptyHint = "Tap the (+) button below to log your first transaction."
		}
		return layout.Inset{Top: unit.Dp(8), Bottom: theme.BottomClearance, Left: theme.Gutter, Right: theme.Gutter}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(16), func(gtx layout.Context) layout.Dimensions {
				return layout.Inset{Top: unit.Dp(28), Bottom: unit.Dp(28), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints.Min.X = gtx.Constraints.Max.X
					return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							title := theme.MediumLabel(th, unit.Sp(15), theme.ColorTextPrimary, emptyTitle)
							return title.Layout(gtx)
						}),
						layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							sub := material.Caption(th.Theme, emptyHint)
							sub.Color = theme.ColorTextMuted
							sub.TextSize = unit.Sp(12)
							return sub.Layout(gtx)
						}),
					)
				})
			})
		})
	}

	items := buildTxListItems(transactions)
	l.List.Axis = layout.Vertical

	var pendingDelete *models.Transaction
	var pendingEdit *models.Transaction

	dims := layout.Inset{Left: theme.Gutter, Right: theme.Gutter}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return l.List.Layout(gtx, len(items), func(gtx layout.Context, idx int) layout.Dimensions {
			item := items[idx]
			bottomPad := unit.Dp(8)
			if idx == len(items)-1 {
				bottomPad = theme.BottomClearance
			}

			if item.isHeader {
				topPad := unit.Dp(8)
				if idx == 0 {
					topPad = unit.Dp(2)
				}
				return layout.Inset{Top: topPad, Bottom: unit.Dp(6), Left: unit.Dp(2), Right: unit.Dp(2)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints.Min.X = gtx.Constraints.Max.X
					return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							lbl := theme.MediumLabel(th, unit.Sp(12), theme.ColorTextMuted, theme.FormatDateDisplay(item.date))
							return lbl.Layout(gtx)
						}),
						layout.Rigid(func(gtx layout.Context) layout.Dimensions {
							netCol := theme.ColorTextMuted
							prefix := ""
							if item.dayNet > 0 {
								netCol = theme.ColorIncome
								prefix = "+"
							}
							lbl := theme.MediumLabel(th, unit.Sp(12), netCol, prefix+theme.FormatCurrency(item.dayNet))
							return lbl.Layout(gtx)
						}),
					)
				})
			}

			tx := item.tx
			st := l.stateFor(tx.ID)

			if st.delete.Clicked(gtx) && pendingDelete == nil {
				cp := tx
				pendingDelete = &cp
			} else if st.row.Clicked(gtx) && pendingEdit == nil {
				cp := tx
				pendingEdit = &cp
			}

			return layout.Inset{Bottom: bottomPad}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(14), func(gtx layout.Context) layout.Dimensions {
					return material.Clickable(gtx, &st.row, func(gtx layout.Context) layout.Dimensions {
						return layout.Inset{Top: unit.Dp(11), Bottom: unit.Dp(11), Left: unit.Dp(12), Right: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							gtx.Constraints.Min.X = gtx.Constraints.Max.X
							return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
								layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
									return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
										layout.Rigid(func(gtx layout.Context) layout.Dimensions {
											pillBg := theme.ColorExpenseSoft
											pillFg := theme.ColorExpense
											sign := "-"
											if tx.Type == models.TypeIncome {
												pillBg = theme.ColorIncomeSoft
												pillFg = theme.ColorIncome
												sign = "+"
											}
											return theme.Card(gtx, pillBg, unit.Dp(10), func(gtx layout.Context) layout.Dimensions {
												return layout.Inset{Top: unit.Dp(6), Bottom: unit.Dp(6), Left: unit.Dp(10), Right: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
													lbl := theme.BoldLabel(th, unit.Sp(14), pillFg, sign)
													return lbl.Layout(gtx)
												})
											})
										}),

										layout.Rigid(layout.Spacer{Width: unit.Dp(12)}.Layout),

										layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
											titleText := tx.Benf
											if titleText == "" {
												titleText = tx.ExpCat
											}
											accLabel := formatAccountLabel(tx.Account)
											subText := accLabel
											if tx.ExpCat != "" && tx.ExpCat != titleText {
												subText = fmt.Sprintf("%s · %s", tx.ExpCat, accLabel)
											}

											return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
												layout.Rigid(func(gtx layout.Context) layout.Dimensions {
													title := theme.MediumLabel(th, unit.Sp(15), theme.ColorTextPrimary, titleText)
													title.MaxLines = 1
													return title.Layout(gtx)
												}),
												layout.Rigid(layout.Spacer{Height: unit.Dp(2)}.Layout),
												layout.Rigid(func(gtx layout.Context) layout.Dimensions {
													sub := material.Caption(th.Theme, subText)
													sub.Color = theme.ColorTextMuted
													sub.TextSize = unit.Sp(11)
													sub.MaxLines = 1
													return sub.Layout(gtx)
												}),
												layout.Rigid(func(gtx layout.Context) layout.Dimensions {
													if tx.Notes == "" {
														return layout.Dimensions{}
													}
													note := material.Caption(th.Theme, tx.Notes)
													note.Color = theme.ColorTextDim
													note.TextSize = unit.Sp(11)
													note.MaxLines = 1
													return layout.Inset{Top: unit.Dp(2)}.Layout(gtx, note.Layout)
												}),
											)
										}),
									)
								}),

								layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),

								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
										layout.Rigid(func(gtx layout.Context) layout.Dimensions {
											amtColor := theme.ColorTextPrimary
											prefix := "-"
											if tx.Type == models.TypeIncome {
												amtColor = theme.ColorIncome
												prefix = "+"
											}
											val := theme.BoldLabel(th, unit.Sp(14), amtColor, prefix+theme.FormatCurrency(tx.Amount))
											val.MaxLines = 1
											return val.Layout(gtx)
										}),
										layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
										layout.Rigid(func(gtx layout.Context) layout.Dimensions {
											btn := material.IconButton(th.Theme, &st.delete, theme.IconClose, "Delete")
											btn.Background = theme.ColorSurfaceElevated
											btn.Color = theme.ColorExpense
											btn.Size = unit.Dp(16)
											btn.Inset = layout.UniformInset(unit.Dp(10))
											return btn.Layout(gtx)
										}),
									)
								}),
							)
						})
					})
				})
			})
		})
	})

	// Apply callbacks after finishing list layout so ReloadData never mutates the
	// slice being iterated.
	if pendingDelete != nil && onDelete != nil {
		onDelete(*pendingDelete)
		gtx.Execute(op.InvalidateCmd{})
	} else if pendingEdit != nil && onEdit != nil {
		onEdit(*pendingEdit)
		gtx.Execute(op.InvalidateCmd{})
	}

	return dims
}
