package theme

import (
	_ "embed"
	"fmt"
	"image"
	"image/color"
	"slices"
	"strings"
	"time"

	"gioui.org/font"
	"gioui.org/font/gofont"
	"gioui.org/font/opentype"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/clip"
	"gioui.org/op/paint"
	"gioui.org/text"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
)

//go:embed fonts/NotoSansBengali-Regular.ttf
var bengaliFontTTF []byte

const (
	// Gutter is the standard outer horizontal inset for screen content.
	Gutter = unit.Dp(16)
	// CardGap is the standard vertical spacing between stacked cards.
	CardGap = unit.Dp(12)
	// MaxAppWidth constrains content width on wide desktop/tablet viewports.
	MaxAppWidth = unit.Dp(540)
	// BottomClearance adds trailing scroll padding so list items clear the floating add button.
	BottomClearance = unit.Dp(24)
)

var (
	ColorBackground      = color.NRGBA{R: 0x09, G: 0x0A, B: 0x0F, A: 0xFF}
	ColorSurface         = color.NRGBA{R: 0x12, G: 0x14, B: 0x1C, A: 0xFF}
	ColorSurfaceElevated = color.NRGBA{R: 0x1A, G: 0x1D, B: 0x29, A: 0xFF}
	ColorBorder          = color.NRGBA{R: 0x26, G: 0x2A, B: 0x3B, A: 0xFF}
	ColorTextPrimary     = color.NRGBA{R: 0xF4, G: 0xF4, B: 0xF5, A: 0xFF}
	ColorTextMuted       = color.NRGBA{R: 0xA1, G: 0xA1, B: 0xAA, A: 0xFF}
	ColorTextDim         = color.NRGBA{R: 0x71, G: 0x71, B: 0x7A, A: 0xFF}
	ColorIncome          = color.NRGBA{R: 0x10, G: 0xB9, B: 0x81, A: 0xFF}
	ColorExpense         = color.NRGBA{R: 0xF4, G: 0x3F, B: 0x5E, A: 0xFF}
	ColorPrimary         = color.NRGBA{R: 0x3B, G: 0x82, B: 0xF6, A: 0xFF}
	ColorAmber           = color.NRGBA{R: 0xF5, G: 0x9E, B: 0x0B, A: 0xFF}

	ColorScrim       = color.NRGBA{A: 0xB4}
	ColorPrimarySoft = color.NRGBA{R: 0x3B, G: 0x82, B: 0xF6, A: 0x24}
	ColorIncomeSoft  = color.NRGBA{R: 0x10, G: 0xB9, B: 0x81, A: 0x24}
	ColorExpenseSoft = color.NRGBA{R: 0xF4, G: 0x3F, B: 0x5E, A: 0x24}
)

var categoryPalette = []color.NRGBA{
	ColorExpense,
	ColorPrimary,
	ColorAmber,
	{R: 0x8B, G: 0x5C, B: 0xF6, A: 0xFF}, // Violet
	{R: 0x06, G: 0xB6, B: 0xD4, A: 0xFF}, // Cyan
	{R: 0xEC, G: 0x48, B: 0x99, A: 0xFF}, // Pink
	{R: 0x14, G: 0xB8, B: 0xA6, A: 0xFF}, // Teal
}

// CategoryColor returns a deterministic accent color for a category row index.
func CategoryColor(index int) color.NRGBA {
	if index < 0 {
		index = -index
	}
	return categoryPalette[index%len(categoryPalette)]
}

type Theme struct {
	*material.Theme
}

func NewTheme() *Theme {
	faces := slices.Clone(gofont.Collection())
	if bengaliFaces, err := opentype.ParseCollection(bengaliFontTTF); err == nil {
		faces = append(faces, bengaliFaces...)
	}

	th := material.NewTheme()
	th.Shaper = text.NewShaper(text.WithCollection(faces))
	th.Bg = ColorBackground
	th.Fg = ColorTextPrimary
	th.Palette.Fg = ColorTextPrimary
	th.Palette.Bg = ColorBackground
	th.Palette.ContrastBg = ColorPrimary
	th.Palette.ContrastFg = ColorTextPrimary
	return &Theme{Theme: th}
}

// formatBDTInteger formats a non-negative whole-taka string with Bangladeshi
// comma grouping (e.g. "100000" -> "1,00,000").
func formatBDTInteger(str string) string {
	n := len(str)
	if n <= 3 {
		return str
	}
	last3 := str[n-3:]
	rest := str[:n-3]
	var parts []string
	for len(rest) > 2 {
		parts = append([]string{rest[len(rest)-2:]}, parts...)
		rest = rest[:len(rest)-2]
	}
	if len(rest) > 0 {
		parts = append([]string{rest}, parts...)
	}
	return strings.Join(parts, ",") + "," + last3
}

// FormatCurrency renders an amount in paisa as BDT, e.g. 1234550 -> ৳12,345.50.
func FormatCurrency(paisa int64) string {
	sign := ""
	if paisa < 0 {
		sign = "-"
		paisa = -paisa
	}
	intPart := paisa / 100
	decPart := paisa % 100

	return fmt.Sprintf("%s৳%s.%02d", sign, formatBDTInteger(fmt.Sprintf("%d", intPart)), decPart)
}

// FormatInputGrouping formats raw keypad input such as "125000.5" as
// "1,25,000.5", preserving trailing decimal points during active entry.
func FormatInputGrouping(raw string) string {
	if raw == "" {
		return "0"
	}
	whole, frac, hasDot := strings.Cut(raw, ".")
	if whole == "" {
		whole = "0"
	}
	grouped := formatBDTInteger(whole)
	if hasDot {
		return grouped + "." + frac
	}
	return grouped
}

func FormatDateDisplay(dateStr string) string {
	if dateStr == "" {
		return ""
	}
	t, err := time.ParseInLocation("2006-01-02", dateStr, time.Local)
	if err != nil {
		return dateStr
	}

	now := time.Now()
	today := time.Date(now.Year(), now.Month(), now.Day(), 0, 0, 0, 0, now.Location())
	yesterday := today.AddDate(0, 0, -1)
	entryDay := time.Date(t.Year(), t.Month(), t.Day(), 0, 0, 0, 0, t.Location())

	if entryDay.Equal(today) {
		return "Today"
	}
	if entryDay.Equal(yesterday) {
		return "Yesterday"
	}
	return t.Format("02 Jan 2006")
}

func FormatMonthDisplay(monthStr string) string {
	if monthStr == "" || monthStr == "all" {
		return "All Time"
	}
	t, err := time.Parse("2006-01", monthStr)
	if err != nil {
		return monthStr
	}
	return t.Format("January 2006")
}

// BoldLabel returns a LabelStyle with SemiBold/Bold weight applied.
func BoldLabel(th *Theme, size unit.Sp, col color.NRGBA, txt string) material.LabelStyle {
	lbl := material.Label(th.Theme, size, txt)
	lbl.Color = col
	lbl.Font.Weight = font.Bold
	return lbl
}

// MediumLabel returns a LabelStyle with Medium weight applied.
func MediumLabel(th *Theme, size unit.Sp, col color.NRGBA, txt string) material.LabelStyle {
	lbl := material.Label(th.Theme, size, txt)
	lbl.Color = col
	lbl.Font.Weight = font.Medium
	return lbl
}

func Card(gtx layout.Context, bg color.NRGBA, radius unit.Dp, w layout.Widget) layout.Dimensions {
	macro := op.Record(gtx.Ops)
	dims := w(gtx)
	call := macro.Stop()

	r := gtx.Dp(radius)
	rect := clip.RRect{
		Rect: image.Rectangle{Max: dims.Size},
		SE:   r,
		SW:   r,
		NW:   r,
		NE:   r,
	}

	paint.FillShape(gtx.Ops, bg, rect.Op(gtx.Ops))
	call.Add(gtx.Ops)
	return dims
}

// CardBordered renders a rounded card with a crisp 1dp border stroke.
func CardBordered(gtx layout.Context, bg, border color.NRGBA, radius unit.Dp, w layout.Widget) layout.Dimensions {
	return widget.Border{
		Color:        border,
		CornerRadius: radius,
		Width:        unit.Dp(1),
	}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		return Card(gtx, bg, radius, w)
	})
}

// TextField renders a single-line or multi-line editor inside an elevated
// bordered container that highlights with ColorPrimary when focused.
func TextField(gtx layout.Context, th *Theme, ed *widget.Editor, hint string) layout.Dimensions {
	borderCol := ColorBorder
	if gtx.Focused(ed) {
		borderCol = ColorPrimary
	}
	return CardBordered(gtx, ColorSurfaceElevated, borderCol, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
		return layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12), Left: unit.Dp(14), Right: unit.Dp(14)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			e := material.Editor(th.Theme, ed, hint)
			e.Color = ColorTextPrimary
			e.HintColor = ColorTextDim
			e.TextSize = unit.Sp(14)
			return e.Layout(gtx)
		})
	})
}

// Pill renders a compact rounded button that highlights with activeBg when active.
func Pill(gtx layout.Context, th *Theme, click *widget.Clickable, label string, active bool, activeBg color.NRGBA, size unit.Sp) layout.Dimensions {
	btn := material.Button(th.Theme, click, label)
	btn.Background = ColorSurfaceElevated
	btn.Color = ColorTextMuted
	if active {
		btn.Background = activeBg
		btn.Color = ColorTextPrimary
		btn.Font.Weight = font.Medium
	}
	btn.CornerRadius = unit.Dp(10)
	btn.TextSize = size
	btn.Inset = layout.Inset{Top: unit.Dp(10), Bottom: unit.Dp(10), Left: unit.Dp(14), Right: unit.Dp(14)}
	return btn.Layout(gtx)
}

// Segment renders a full-width toggle button used inside segmented controls.
func Segment(gtx layout.Context, th *Theme, click *widget.Clickable, label string, active bool, activeBg color.NRGBA) layout.Dimensions {
	btn := material.Button(th.Theme, click, label)
	btn.Background = ColorSurfaceElevated
	btn.Color = ColorTextMuted
	if active {
		btn.Background = activeBg
		btn.Color = ColorTextPrimary
		btn.Font.Weight = font.SemiBold
	}
	btn.CornerRadius = unit.Dp(10)
	btn.TextSize = unit.Sp(14)
	btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12)}
	return btn.Layout(gtx)
}
