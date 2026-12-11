package components

import (
	"fmt"
	"image/color"
	"io"
	"strings"

	"gioui.org/font"
	"gioui.org/io/clipboard"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/ui/theme"
)

type SettingsView struct {
	List layout.List

	CopyDeviceIDBtn widget.Clickable
	SaveCSVBtn      widget.Clickable
	CopyCSVBtn      widget.Clickable
	ResetDataBtn    widget.Clickable
	CancelResetBtn  widget.Clickable

	confirmReset bool
}

func (s *SettingsView) Layout(
	gtx layout.Context,
	th *theme.Theme,
	stats models.SyncStats,
	onSaveCSV func(),
	onCopyCSV func() (string, error),
	onCopyMsg func(string),
	onResetData func(),
) layout.Dimensions {
	if s.CopyDeviceIDBtn.Clicked(gtx) && stats.DeviceID != "" {
		gtx.Execute(clipboard.WriteCmd{
			Type: "text/plain",
			Data: io.NopCloser(strings.NewReader(stats.DeviceID)),
		})
		if onCopyMsg != nil {
			onCopyMsg("Copied device UUID")
		}
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.SaveCSVBtn.Clicked(gtx) && onSaveCSV != nil {
		onSaveCSV()
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.CopyCSVBtn.Clicked(gtx) && onCopyCSV != nil {
		if csvText, err := onCopyCSV(); err == nil {
			gtx.Execute(clipboard.WriteCmd{
				Type: "text/plain",
				Data: io.NopCloser(strings.NewReader(csvText)),
			})
			if onCopyMsg != nil {
				onCopyMsg(fmt.Sprintf("Copied CSV (%d records) to clipboard", stats.ActiveRecords))
			}
		}
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.ResetDataBtn.Clicked(gtx) && onResetData != nil {
		if s.confirmReset {
			s.confirmReset = false
			onResetData()
		} else {
			s.confirmReset = true
		}
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.CancelResetBtn.Clicked(gtx) {
		s.confirmReset = false
		gtx.Execute(op.InvalidateCmd{})
	}

	gtx.Constraints.Min.X = gtx.Constraints.Max.X
	s.List.Axis = layout.Vertical

	return layout.Inset{Left: theme.Gutter, Right: theme.Gutter}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return s.List.Layout(gtx, 4, func(gtx layout.Context, idx int) layout.Dimensions {
			switch idx {
			case 0:
				return s.layoutIdentityCard(gtx, th, stats)
			case 1:
				return s.layoutBackupCard(gtx, th, stats)
			case 2:
				return s.layoutAboutCard(gtx, th)
			case 3:
				return s.layoutDangerCard(gtx, th, stats)
			}
			return layout.Dimensions{}
		})
	})
}

func (s *SettingsView) layoutIdentityCard(gtx layout.Context, th *theme.Theme, stats models.SyncStats) layout.Dimensions {
	return layout.Inset{Bottom: theme.CardGap}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "Device Identity & Sync UUID").Layout(gtx)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return theme.CardBordered(gtx, theme.ColorSurfaceElevated, theme.ColorBorder, unit.Dp(10), func(gtx layout.Context) layout.Dimensions {
							return layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(12), Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
								gtx.Constraints.Min.X = gtx.Constraints.Max.X
								return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
									layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
										idLbl := material.Caption(th.Theme, stats.DeviceID)
										idLbl.Color = theme.ColorPrimary
										idLbl.TextSize = unit.Sp(12)
										idLbl.MaxLines = 1
										return idLbl.Layout(gtx)
									}),
									layout.Rigid(func(gtx layout.Context) layout.Dimensions {
										btn := material.IconButton(th.Theme, &s.CopyDeviceIDBtn, theme.IconCopy, "Copy Device UUID")
										btn.Background = theme.ColorSurface
										btn.Color = theme.ColorTextMuted
										btn.Size = unit.Dp(14)
										btn.Inset = layout.UniformInset(unit.Dp(6))
										return btn.Layout(gtx)
									}),
								)
							})
						})
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Spacing: layout.SpaceBetween}.Layout(gtx,
							s.statCard(gtx, th, "Active", fmt.Sprintf("%d", stats.ActiveRecords), theme.ColorIncome),
							layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
							s.statCard(gtx, th, "Tombstones", fmt.Sprintf("%d", stats.DeletedRecords), theme.ColorTextMuted),
							layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
							s.statCard(gtx, th, "Total", fmt.Sprintf("%d", stats.TotalRecords), theme.ColorPrimary),
						)
					}),
				)
			})
		})
	})
}

func (s *SettingsView) statCard(gtx layout.Context, th *theme.Theme, label, val string, valCol color.NRGBA) layout.FlexChild {
	return layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurfaceElevated, theme.ColorBorder, unit.Dp(10), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(10), Bottom: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Vertical, Alignment: layout.Middle}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						lbl := material.Caption(th.Theme, label)
						lbl.Color = theme.ColorTextMuted
						lbl.TextSize = unit.Sp(11)
						return lbl.Layout(gtx)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(2)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						v := theme.BoldLabel(th, unit.Sp(16), valCol, val)
						return v.Layout(gtx)
					}),
				)
			})
		})
	})
}

func (s *SettingsView) layoutBackupCard(gtx layout.Context, th *theme.Theme, stats models.SyncStats) layout.Dimensions {
	return layout.Inset{Bottom: theme.CardGap}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "Backup & CSV Export").Layout(gtx)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(6)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						lbl := material.Caption(th.Theme, fmt.Sprintf("Export all %d active transactions as a standard CSV spreadsheet.", stats.ActiveRecords))
						lbl.Color = theme.ColorTextMuted
						lbl.TextSize = unit.Sp(12)
						return lbl.Layout(gtx)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(12)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								btn := material.Button(th.Theme, &s.SaveCSVBtn, "Save CSV")
								btn.Background = theme.ColorPrimary
								btn.Color = theme.ColorTextPrimary
								btn.Font.Weight = font.Medium
								btn.CornerRadius = unit.Dp(10)
								btn.TextSize = unit.Sp(13)
								btn.Inset = layout.Inset{Top: unit.Dp(11), Bottom: unit.Dp(11)}
								return btn.Layout(gtx)
							}),
							layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
							layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
								btn := material.Button(th.Theme, &s.CopyCSVBtn, "Copy CSV")
								btn.Background = theme.ColorSurfaceElevated
								btn.Color = theme.ColorTextPrimary
								btn.Font.Weight = font.Medium
								btn.CornerRadius = unit.Dp(10)
								btn.TextSize = unit.Sp(13)
								btn.Inset = layout.Inset{Top: unit.Dp(11), Bottom: unit.Dp(11)}
								return btn.Layout(gtx)
							}),
						)
					}),
				)
			})
		})
	})
}

func (s *SettingsView) layoutAboutCard(gtx layout.Context, th *theme.Theme) layout.Dimensions {
	return layout.Inset{Bottom: theme.CardGap}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						return theme.BoldLabel(th, unit.Sp(16), theme.ColorTextPrimary, "About Wallet "+AppVersion).Layout(gtx)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						txt := "Wallet is a pure Go application built with Gio (gioui.org) and embedded SQLite (modernc.org/sqlite). All transactions are stored locally on your device in exact integer paisa without cloud intermediaries or external telemetry."
						lbl := material.Body2(th.Theme, txt)
						lbl.Color = theme.ColorTextMuted
						lbl.TextSize = unit.Sp(12)
						return lbl.Layout(gtx)
					}),
				)
			})
		})
	})
}

func (s *SettingsView) layoutDangerCard(gtx layout.Context, th *theme.Theme, stats models.SyncStats) layout.Dimensions {
	return layout.Inset{Bottom: theme.BottomClearance}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		border := theme.ColorBorder
		if s.confirmReset {
			border = theme.ColorExpense
		}
		return theme.CardBordered(gtx, theme.ColorSurface, border, unit.Dp(18), func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{Top: unit.Dp(16), Bottom: unit.Dp(16), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								return theme.BoldLabel(th, unit.Sp(15), theme.ColorExpense, "Delete All Transactions").Layout(gtx)
							}),
							layout.Rigid(func(gtx layout.Context) layout.Dimensions {
								if s.confirmReset {
									return layout.Dimensions{}
								}
								btn := material.Button(th.Theme, &s.ResetDataBtn, "Delete All")
								btn.Background = theme.ColorExpense
								btn.Color = theme.ColorTextPrimary
								btn.Font.Weight = font.Medium
								btn.CornerRadius = unit.Dp(8)
								btn.TextSize = unit.Sp(11)
								btn.Inset = layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(12), Right: unit.Dp(12)}
								return btn.Layout(gtx)
							}),
						)
					}),
					layout.Rigid(layout.Spacer{Height: unit.Dp(8)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						txt := "Deletes every transaction on this device and writes tombstones that sync to paired devices."
						if s.confirmReset {
							txt = fmt.Sprintf("Delete all %d transactions? This action will sync to other paired devices.", stats.ActiveRecords)
						}
						d := material.Caption(th.Theme, txt)
						d.Color = theme.ColorTextMuted
						if s.confirmReset {
							d.Color = theme.ColorExpense
						}
						d.TextSize = unit.Sp(12)
						return d.Layout(gtx)
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if !s.confirmReset {
							return layout.Dimensions{}
						}
						return layout.Inset{Top: unit.Dp(12)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
							gtx.Constraints.Min.X = gtx.Constraints.Max.X
							return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
								layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
									btn := material.Button(th.Theme, &s.CancelResetBtn, "Cancel")
									btn.Background = theme.ColorSurfaceElevated
									btn.Color = theme.ColorTextPrimary
									btn.CornerRadius = unit.Dp(10)
									btn.TextSize = unit.Sp(13)
									btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12)}
									return btn.Layout(gtx)
								}),
								layout.Rigid(layout.Spacer{Width: unit.Dp(10)}.Layout),
								layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
									btn := material.Button(th.Theme, &s.ResetDataBtn, "Confirm Delete")
									btn.Background = theme.ColorExpense
									btn.Color = theme.ColorTextPrimary
									btn.Font.Weight = font.SemiBold
									btn.CornerRadius = unit.Dp(10)
									btn.TextSize = unit.Sp(13)
									btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12)}
									return btn.Layout(gtx)
								}),
							)
						})
					}),
				)
			})
		})
	})
}
