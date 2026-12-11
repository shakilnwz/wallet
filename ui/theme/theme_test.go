package theme

import (
	"testing"

	"gioui.org/font"
	"gioui.org/text"
	"golang.org/x/image/math/fixed"
)

func TestFormatCurrency(t *testing.T) {
	tests := map[int64]string{
		0:          "৳0.00",
		5:          "৳0.05",
		30:         "৳0.30",
		123456:     "৳1,234.56",
		1234550:    "৳12,345.50",
		1000000000: "৳1,00,00,000.00",
		-150050:    "-৳1,500.50",
	}
	for paisa, want := range tests {
		if got := FormatCurrency(paisa); got != want {
			t.Errorf("FormatCurrency(%d) = %q, want %q", paisa, got, want)
		}
	}
}

func TestFormatInputGrouping(t *testing.T) {
	tests := map[string]string{
		"":         "0",
		"0":        "0",
		"0.":       "0.",
		".5":       "0.5",
		"1234":     "1,234",
		"125000":   "1,25,000",
		"125000.5": "1,25,000.5",
	}
	for raw, want := range tests {
		if got := FormatInputGrouping(raw); got != want {
			t.Errorf("FormatInputGrouping(%q) = %q, want %q", raw, got, want)
		}
	}
}

func TestCategoryColor(t *testing.T) {
	c0 := CategoryColor(0)
	cNeg := CategoryColor(-1)
	if c0 != categoryPalette[0] {
		t.Errorf("CategoryColor(0) = %v, want %v", c0, categoryPalette[0])
	}
	if cNeg != categoryPalette[1] {
		t.Errorf("CategoryColor(-1) = %v, want %v", cNeg, categoryPalette[1])
	}
}

func TestNewThemeShapesTakaAndBengali(t *testing.T) {
	th := NewTheme()
	for _, weight := range []font.Weight{font.Normal, font.Medium, font.Bold} {
		for _, sample := range []string{"৳1,234.56", "টাকা"} {
			th.Shaper.LayoutString(text.Parameters{
				Font:     font.Font{Weight: weight},
				PxPerEm:  fixed.I(16),
				MaxWidth: 1000,
			}, sample)
			count := 0
			for {
				g, ok := th.Shaper.NextGlyph()
				if !ok {
					break
				}
				if g.Advance <= 0 {
					t.Errorf("weight=%v sample=%q glyph %d has non-positive advance %v", weight, sample, count, g.Advance)
				}
				count++
			}
			if count == 0 {
				t.Errorf("weight=%v sample=%q produced 0 glyphs", weight, sample)
			}
		}
	}
}
