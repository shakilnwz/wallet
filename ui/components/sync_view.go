package components

import (
	"fmt"
	"image"
	"io"
	"strings"

	"gioui.org/font"
	"gioui.org/io/clipboard"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/ui/theme"
)

type SyncView struct {
	List layout.List

	PeerAddrEditor widget.Editor
	SyncNowBtn     widget.Clickable
	ToggleServer   widget.Clickable
	CopyAddrBtn    widget.Clickable

	StatusMsg string
	StatusErr bool
	Syncing   bool
}

// SetStatus shows a sync status line, in red when isErr.
func (s *SyncView) SetStatus(msg string, isErr bool) {
	s.StatusMsg, s.StatusErr = msg, isErr
}

func (s *SyncView) Layout(
	gtx layout.Context,
	th *theme.Theme,
	localIP string,
	serverRunning bool,
	serverPort int,
	onToggleServer func(),
	onSyncWithPeer func(peerAddr string),
	onCopied func(msg string),
) layout.Dimensions {
	s.PeerAddrEditor.SingleLine = true
	s.PeerAddrEditor.Submit = true

	if s.ToggleServer.Clicked(gtx) && onToggleServer != nil {
		onToggleServer()
		gtx.Execute(op.InvalidateCmd{})
	}

	triggerSync := func() {
		if onSyncWithPeer == nil || s.Syncing {
			return
		}
		addr := strings.TrimSpace(s.PeerAddrEditor.Text())
		if addr == "" {
			s.SetStatus("Enter the other device's address first.", true)
		} else {
			onSyncWithPeer(addr)
		}
		gtx.Execute(op.InvalidateCmd{})
	}

	for {
		ev, ok := s.PeerAddrEditor.Update(gtx)
		if !ok {
			break
		}
		if _, isSub := ev.(widget.SubmitEvent); isSub {
			triggerSync()
		}
	}

	if s.SyncNowBtn.Clicked(gtx) {
		triggerSync()
	}

	if s.CopyAddrBtn.Clicked(gtx) && localIP != "" {
		addr := fmt.Sprintf("%s:%d", localIP, serverPort)
		gtx.Execute(clipboard.WriteCmd{
			Type: "text/plain",
			Data: io.NopCloser(strings.NewReader(addr)),
		})
		if onCopied != nil {
			onCopied("Copied " + addr)
		}
		gtx.Execute(op.InvalidateCmd{})
	}

	gtx.Constraints.Min.X = gtx.Constraints.Max.X
	s.List.Axis = layout.Vertical

	return layout.Inset{Left: theme.Gutter, Right: theme.Gutter}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return s.List.Layout(gtx, 2, func(gtx layout.Context, idx int) layout.Dimensions {
			switch idx {
			case 0:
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
											return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
												layout.Rigid(func(gtx layout.Context) layout.Dimensions {
													dotCol := theme.ColorTextDim
													if serverRunning {
														dotCol = theme.ColorIncome
													}
													return theme.Card(gtx, dotCol, unit.Dp(4), func(gtx layout.Context) layout.Dimensions {
														px := gtx.Dp(unit.Dp(8))
														return layout.Dimensions{Size: image.Pt(px, px)}
													})
												}),
												layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
												layout.Rigid(func(gtx layout.Context) layout.Dimensions {
													return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "Local Sync Server").Layout(gtx)
												}),
											)
										}),
										layout.Rigid(func(gtx layout.Context) layout.Dimensions {
											btnText := "Start Server"
											btnBg := theme.ColorPrimary
											if serverRunning {
												btnText = "Stop Server"
												btnBg = theme.ColorExpense
											}
											btn := material.Button(th.Theme, &s.ToggleServer, btnText)
											btn.Background = btnBg
											btn.Color = theme.ColorTextPrimary
											btn.Font.Weight = font.Medium
											btn.CornerRadius = unit.Dp(10)
											btn.TextSize = unit.Sp(12)
											btn.Inset = layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(14), Right: unit.Dp(14)}
											return btn.Layout(gtx)
										}),
									)
								}),
								layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									txt := "Start the server so other devices on the same Wi-Fi can sync with this one."
									if serverRunning && localIP == "" {
										txt = fmt.Sprintf("Running on port %d, but this device doesn't seem to be on a Wi-Fi network.", serverPort)
									} else if serverRunning {
										txt = "On the other device, enter this address and tap Sync:"
									}
									desc := material.Caption(th.Theme, txt)
									desc.Color = theme.ColorTextMuted
									desc.TextSize = unit.Sp(12)
									return desc.Layout(gtx)
								}),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									if !serverRunning || localIP == "" {
										return layout.Dimensions{}
									}
									return layout.Inset{Top: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
										return theme.CardBordered(gtx, theme.ColorSurfaceElevated, theme.ColorBorder, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
											return layout.Inset{Top: unit.Dp(10), Bottom: unit.Dp(10), Left: unit.Dp(14), Right: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
												gtx.Constraints.Min.X = gtx.Constraints.Max.X
												return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
													layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
														lbl := theme.BoldLabel(th, unit.Sp(17), theme.ColorPrimary, fmt.Sprintf("%s:%d", localIP, serverPort))
														lbl.MaxLines = 1
														return lbl.Layout(gtx)
													}),
													layout.Rigid(func(gtx layout.Context) layout.Dimensions {
														btn := material.IconButton(th.Theme, &s.CopyAddrBtn, theme.IconCopy, "Copy Address")
														btn.Background = theme.ColorSurface
														btn.Color = theme.ColorTextPrimary
														btn.Size = unit.Dp(16)
														btn.Inset = layout.UniformInset(unit.Dp(8))
														return btn.Layout(gtx)
													}),
												)
											})
										})
									})
								}),
							)
						})
					})
				})

			case 1:
				return layout.Inset{Bottom: theme.BottomClearance}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints.Min.X = gtx.Constraints.Max.X
					return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
						return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							gtx.Constraints.Min.X = gtx.Constraints.Max.X
							return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "Sync With Peer").Layout(gtx)
								}),
								layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									desc := material.Caption(th.Theme, "Enter peer IP and port from the other device running Wallet:")
									desc.Color = theme.ColorTextMuted
									desc.TextSize = unit.Sp(12)
									return desc.Layout(gtx)
								}),
								layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									return theme.TextField(gtx, th, &s.PeerAddrEditor, "e.g. 192.168.1.100:8080")
								}),
								layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									label, bg := "Two-Way Sync Now", theme.ColorPrimary
									btnCtx := gtx
									if s.Syncing {
										label, bg = "Syncing...", theme.ColorSurfaceElevated
										btnCtx = gtx.Disabled()
									}
									btnCtx.Constraints.Min.X = btnCtx.Constraints.Max.X
									btn := material.Button(th.Theme, &s.SyncNowBtn, label)
									btn.Background = bg
									btn.Color = theme.ColorTextPrimary
									btn.Font.Weight = font.SemiBold
									btn.CornerRadius = unit.Dp(12)
									btn.TextSize = unit.Sp(14)
									btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12)}
									return btn.Layout(btnCtx)
								}),
								layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
								layout.Rigid(func(gtx layout.Context) layout.Dimensions {
									if s.StatusMsg == "" {
										return layout.Dimensions{}
									}
									status := material.Caption(th.Theme, s.StatusMsg)
									status.Color = theme.ColorIncome
									if s.StatusErr {
										status.Color = theme.ColorExpense
									} else if s.Syncing {
										status.Color = theme.ColorTextMuted
									}
									status.TextSize = unit.Sp(12)
									return status.Layout(gtx)
								}),
							)
						})
					})
				})
			}
			return layout.Dimensions{}
		})
	})
}
