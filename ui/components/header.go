package components

import (
	"fmt"
	"image"

	"gioui.org/font"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/ui/theme"
)

type Header struct {
	RefreshBtn widget.Clickable
	ActionBtn  widget.Clickable
	SyncPill   widget.Clickable
}

func (h *Header) Layout(
	gtx layout.Context,
	th *theme.Theme,
	title string,
	subtitle string,
	actionLabel string,
	syncRunning bool,
	syncPort int,
	onOpenSync func(),
	onRefresh func(),
	onAction func(),
) layout.Dimensions {
	changed := false
	if h.RefreshBtn.Clicked(gtx) && onRefresh != nil {
		onRefresh()
		changed = true
	}
	if h.ActionBtn.Clicked(gtx) && onAction != nil {
		onAction()
		changed = true
	}
	if h.SyncPill.Clicked(gtx) && onOpenSync != nil {
		onOpenSync()
		changed = true
	}
	if changed {
		gtx.Execute(op.InvalidateCmd{})
	}

	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	return layout.Inset{
		Top:    unit.Dp(12),
		Bottom: unit.Dp(10),
		Left:   theme.Gutter,
		Right:  theme.Gutter,
	}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return layout.Flex{
			Axis:      layout.Horizontal,
			Alignment: layout.Middle,
			Spacing:   layout.SpaceBetween,
		}.Layout(gtx,
			layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						lbl := theme.BoldLabel(th, unit.Sp(24), theme.ColorTextPrimary, title)
						lbl.MaxLines = 1
						return lbl.Layout(gtx)
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if subtitle == "" {
							return layout.Dimensions{}
						}
						sub := material.Caption(th.Theme, subtitle)
						sub.Color = theme.ColorTextMuted
						sub.TextSize = unit.Sp(12)
						sub.MaxLines = 1
						return sub.Layout(gtx)
					}),
				)
			}),

			layout.Rigid(func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if !syncRunning || onOpenSync == nil {
							return layout.Dimensions{}
						}
						return layout.Inset{Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							return material.Clickable(gtx, &h.SyncPill, func(gtx layout.Context) layout.Dimensions {
								return theme.CardBordered(gtx, theme.ColorIncomeSoft, theme.ColorIncome, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
									return layout.Inset{Top: unit.Dp(6), Bottom: unit.Dp(6), Left: unit.Dp(10), Right: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
										return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												return theme.Card(gtx, theme.ColorIncome, unit.Dp(3), func(gtx layout.Context) layout.Dimensions {
													px := gtx.Dp(unit.Dp(6))
													return layout.Dimensions{Size: image.Pt(px, px)}
												})
											}),
											layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
											layout.Rigid(func(gtx layout.Context) layout.Dimensions {
												lbl := theme.MediumLabel(th, unit.Sp(11), theme.ColorIncome, fmt.Sprintf("Sync :%d", syncPort))
												return lbl.Layout(gtx)
											}),
										)
									})
								})
							})
						})
					}),

					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if actionLabel == "" || onAction == nil {
							return layout.Dimensions{}
						}
						return layout.Inset{Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							btn := material.Button(th.Theme, &h.ActionBtn, actionLabel)
							btn.Background = theme.ColorSurfaceElevated
							btn.Color = theme.ColorPrimary
							btn.Font.Weight = font.Medium
							btn.CornerRadius = unit.Dp(10)
							btn.TextSize = unit.Sp(12)
							btn.Inset = layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(12), Right: unit.Dp(12)}
							return btn.Layout(gtx)
						})
					}),

					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if onRefresh == nil {
							return layout.Dimensions{}
						}
						btn := material.IconButton(th.Theme, &h.RefreshBtn, theme.IconRefresh, "Refresh")
						btn.Background = theme.ColorSurfaceElevated
						btn.Color = theme.ColorTextMuted
						btn.Size = unit.Dp(18)
						btn.Inset = layout.UniformInset(unit.Dp(10))
						return btn.Layout(gtx)
					}),
				)
			}),
		)
	})
}
