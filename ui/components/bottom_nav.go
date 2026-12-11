package components

import (
	"image"

	"gioui.org/font"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/ui/theme"
)

type Tab int

const (
	TabHome Tab = iota
	TabLedger
	TabInsights
	TabSync
	TabSettings
)

type BottomNav struct {
	HomeBtn     widget.Clickable
	LedgerBtn   widget.Clickable
	InsightsBtn widget.Clickable
	DrawerBtn   widget.Clickable
	AddBtn      widget.Clickable
}

func (b *BottomNav) Layout(
	gtx layout.Context,
	th *theme.Theme,
	currentTab Tab,
	onSelectTab func(Tab),
	onOpenAdd func(),
	onToggleDrawer func(),
) layout.Dimensions {
	changed := false
	if b.HomeBtn.Clicked(gtx) && onSelectTab != nil {
		onSelectTab(TabHome)
		changed = true
	}
	if b.LedgerBtn.Clicked(gtx) && onSelectTab != nil {
		onSelectTab(TabLedger)
		changed = true
	}
	if b.InsightsBtn.Clicked(gtx) && onSelectTab != nil {
		onSelectTab(TabInsights)
		changed = true
	}
	if b.DrawerBtn.Clicked(gtx) && onToggleDrawer != nil {
		onToggleDrawer()
		changed = true
	}
	if b.AddBtn.Clicked(gtx) && onOpenAdd != nil {
		onOpenAdd()
		changed = true
	}

	if changed {
		gtx.Execute(op.InvalidateCmd{})
	}

	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	return layout.Inset{
		Bottom: unit.Dp(10),
		Left:   theme.Gutter,
		Right:  theme.Gutter,
	}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return layout.Stack{Alignment: layout.S}.Layout(gtx,
			layout.Expanded(func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(20), func(gtx layout.Context) layout.Dimensions {
					return layout.Inset{
						Top:    unit.Dp(6),
						Bottom: unit.Dp(6),
						Left:   unit.Dp(6),
						Right:  unit.Dp(6),
					}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{
							Axis:      layout.Horizontal,
							Alignment: layout.Middle,
							Spacing:   layout.SpaceBetween,
							Gap:       4,
						}.Layout(gtx,
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return b.layoutTabBtn(gtx, th, &b.HomeBtn, theme.IconHome, "Home", currentTab == TabHome)
							}),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return b.layoutTabBtn(gtx, th, &b.LedgerBtn, theme.IconLedger, "Ledger", currentTab == TabLedger)
							}),
							layout.Rigid(layout.Spacer{Width: unit.Dp(64)}.Layout),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return b.layoutTabBtn(gtx, th, &b.InsightsBtn, theme.IconInsights, "Insights", currentTab == TabInsights)
							}),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								return b.layoutTabBtn(gtx, th, &b.DrawerBtn, theme.IconMenu, "More", currentTab == TabSync || currentTab == TabSettings)
							}),
						)
					})
				})
			}),

			// Floating add button. Return zero dimensions so the overlay does not
			// stretch the navigation bar height.
			layout.Stacked(func(gtx layout.Context) layout.Dimensions {
				btn := material.IconButton(th.Theme, &b.AddBtn, theme.IconAdd, "Add Transaction")
				btn.Background = theme.ColorPrimary
				btn.Color = theme.ColorTextPrimary
				btn.Size = unit.Dp(34)
				btn.Inset = layout.UniformInset(unit.Dp(13))

				macro := op.Record(gtx.Ops)
				dims := btn.Layout(gtx)
				call := macro.Stop()

				shift := op.Offset(image.Point{
					X: -dims.Size.X / 2,
					Y: -dims.Size.Y - gtx.Dp(unit.Dp(10)),
				}).Push(gtx.Ops)
				call.Add(gtx.Ops)
				shift.Pop()

				return layout.Dimensions{}
			}),
		)
	})
}

func (b *BottomNav) layoutTabBtn(
	gtx layout.Context,
	th *theme.Theme,
	click *widget.Clickable,
	ic *widget.Icon,
	label string,
	isActive bool,
) layout.Dimensions {
	col := theme.ColorTextMuted
	bg := theme.ColorSurface
	weight := font.Normal
	if isActive {
		col = theme.ColorTextPrimary
		bg = theme.ColorSurfaceElevated
		weight = font.Medium
	}

	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	return theme.Card(gtx, bg, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
		return material.Clickable(gtx, click, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Inset{Top: unit.Dp(7), Bottom: unit.Dp(7), Left: unit.Dp(2), Right: unit.Dp(2)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							return theme.LayoutIcon(gtx, ic, col, unit.Dp(22))
						})
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(2)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						lbl := material.Caption(th.Theme, label)
						lbl.Color = col
						lbl.Font.Weight = weight
						lbl.TextSize = unit.Sp(10)
						lbl.MaxLines = 1
						return layout.Center.Layout(gtx, lbl.Layout)
					}),
				)
			})
		})
	})
}
