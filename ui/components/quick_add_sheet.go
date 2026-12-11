package components

import (
	"image"
	"image/color"
	"slices"
	"strings"
	"time"

	"gioui.org/app"
	"gioui.org/font"
	"gioui.org/io/event"
	"gioui.org/io/key"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/clip"
	"gioui.org/op/paint"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/core/money"
	"github.com/shakilnwz/wallet/ui/theme"
)

var defaultExpenseCats = []string{
	"Food & Dining",
	"Housing & Rent",
	"Internet",
	"Utilities",
	"Groceries",
	"Transport",
	"Healthcare",
	"Shopping",
	"Personal",
	"Other",
}

var defaultIncomeCats = []string{
	"Salary",
	"Carry Forward",
	"Freelance",
	"Investments",
	"Bonus",
	"Gift",
	"Other",
}

// DefaultCategories returns the built-in categories for a transaction type.
func DefaultCategories(t models.TransactionType) []string {
	if t == models.TypeIncome {
		return defaultIncomeCats
	}
	return defaultExpenseCats
}

type QuickAddSheet struct {
	IsOpen bool

	Categories    func(models.TransactionType) []string
	Beneficiaries func(models.TransactionType) []string

	EditingID       string // set when editing an existing transaction
	Type            models.TransactionType
	AmountStr       string
	BenfEditor      widget.Editor
	Category        string
	Account         models.AccountType
	Date            time.Time
	NotesEditor     widget.Editor
	CustomCatEditor widget.Editor
	ErrMsg          string

	cats  []string
	benfs []string

	addingCat      bool
	focusCustomCat bool

	// Controls
	TypeExpenseBtn widget.Clickable
	TypeIncomeBtn  widget.Clickable
	CloseBtn       widget.Clickable
	SubmitBtn      widget.Clickable

	AccountBankBtn widget.Clickable
	AccountCashBtn widget.Clickable

	TodayBtn     widget.Clickable
	YesterdayBtn widget.Clickable
	PrevDayBtn   widget.Clickable
	NextDayBtn   widget.Clickable

	NewCatBtn    widget.Clickable
	SaveCatBtn   widget.Clickable
	CancelCatBtn widget.Clickable

	CatBtns      []widget.Clickable
	CatList      layout.List
	BenfChipBtns []widget.Clickable
	BenfList     layout.List
	Body         widget.List

	scrim widget.Clickable
	sheet widget.Clickable

	blurPending bool

	Keypad Keypad

	anim *FloatAnim
}

func today() time.Time {
	y, m, d := time.Now().Date()
	return time.Date(y, m, d, 0, 0, 0, 0, time.Local)
}

func (s *QuickAddSheet) ensureAnim() {
	if s.anim == nil {
		s.anim = NewFloatAnim(0, 240*time.Millisecond)
	}
}

// Open shows an empty sheet for a new transaction.
func (s *QuickAddSheet) Open() {
	s.open()
	s.EditingID = ""
	s.AmountStr = ""
	s.Account = models.AccountBank
	s.Date = today()
	s.BenfEditor.SetText("")
	s.NotesEditor.SetText("")
	s.setType(models.TypeExpense, "")
}

// OpenEdit shows the sheet pre-filled with an existing transaction.
func (s *QuickAddSheet) OpenEdit(tx models.Transaction) {
	s.open()
	s.EditingID = tx.ID
	s.AmountStr = money.ToInput(tx.Amount)
	s.Account = tx.Account
	s.Date = today()
	if d, err := time.ParseInLocation("2006-01-02", tx.Date, time.Local); err == nil {
		s.Date = d
	}
	benf := tx.Benf
	if benf == tx.ExpCat {
		benf = ""
	}
	s.BenfEditor.SetText(benf)
	s.NotesEditor.SetText(tx.Notes)
	s.setType(tx.Type, tx.ExpCat)
}

func (s *QuickAddSheet) open() {
	s.IsOpen = true
	s.ErrMsg = ""
	s.addingCat = false
	s.focusCustomCat = false
	s.CustomCatEditor.SetText("")
	s.BenfEditor.SingleLine = true
	s.BenfEditor.Submit = true
	s.NotesEditor.SingleLine = true
	s.NotesEditor.Submit = true
	s.CustomCatEditor.SingleLine = true
	s.CustomCatEditor.Submit = true
	s.Body.Axis = layout.Vertical
	s.Body.Position = layout.Position{}
	s.CatList.Axis = layout.Horizontal
	s.CatList.Position = layout.Position{}
	s.BenfList.Axis = layout.Horizontal
	s.BenfList.Position = layout.Position{}
	s.ensureAnim()
	s.anim.SetTarget(1.0)
}

func (s *QuickAddSheet) Close() {
	s.IsOpen = false
	s.addingCat = false
	s.blurPending = true
	s.ensureAnim()
	s.anim.SetTarget(0.0)
}

func (s *QuickAddSheet) setType(t models.TransactionType, category string) {
	s.Type = t
	s.addingCat = false
	if s.Categories != nil {
		s.cats = s.Categories(t)
	} else {
		s.cats = DefaultCategories(t)
	}
	if category != "" && !slices.Contains(s.cats, category) {
		s.cats = append([]string{category}, s.cats...)
	}
	switch {
	case category != "":
		s.Category = category
	case len(s.cats) > 0:
		s.Category = s.cats[0]
	default:
		s.Category = "Other"
	}
	if len(s.CatBtns) < len(s.cats) {
		s.CatBtns = make([]widget.Clickable, len(s.cats))
	}

	s.benfs = nil
	if s.Beneficiaries != nil {
		for _, b := range s.Beneficiaries(t) {
			b = strings.TrimSpace(b)
			if b != "" && !slices.Contains(s.cats, b) && !slices.Contains(s.benfs, b) {
				s.benfs = append(s.benfs, b)
				if len(s.benfs) >= 8 {
					break
				}
			}
		}
	}
	if len(s.BenfChipBtns) < len(s.benfs) {
		s.BenfChipBtns = make([]widget.Clickable, len(s.benfs))
	}
}

func (s *QuickAddSheet) commitCustomCategory() {
	name := strings.TrimSpace(s.CustomCatEditor.Text())
	if name == "" {
		s.addingCat = false
		return
	}
	if !slices.Contains(s.cats, name) {
		s.cats = append([]string{name}, s.cats...)
		if len(s.CatBtns) < len(s.cats) {
			s.CatBtns = make([]widget.Clickable, len(s.cats))
		}
	}
	s.Category = name
	s.CustomCatEditor.SetText("")
	s.addingCat = false
	s.CatList.Position = layout.Position{}
}

func (s *QuickAddSheet) trySubmit(onSubmit func(tx models.Transaction) error) {
	amt, err := money.Parse(s.AmountStr)
	if err != nil || amt <= 0 {
		s.ErrMsg = "Enter an amount above ৳0"
		return
	}
	benf := strings.TrimSpace(s.BenfEditor.Text())
	if benf == "" {
		benf = s.Category
	}
	tx := models.Transaction{
		ID:      s.EditingID,
		Date:    s.Date.Format("2006-01-02"),
		Type:    s.Type,
		Benf:    benf,
		ExpCat:  s.Category,
		Amount:  amt,
		Account: s.Account,
		Notes:   strings.TrimSpace(s.NotesEditor.Text()),
	}
	if onSubmit != nil {
		if err := onSubmit(tx); err != nil {
			s.ErrMsg = err.Error()
			return
		}
	}
	s.Close()
}

func (s *QuickAddSheet) Layout(
	gtx layout.Context,
	th *theme.Theme,
	insets app.Insets,
	allowBack bool,
	onSubmit func(tx models.Transaction) error,
) layout.Dimensions {
	s.ensureAnim()
	progress := s.anim.Update(gtx)

	if s.blurPending {
		s.blurPending = false
		gtx.Execute(key.FocusCmd{})
	}

	if !s.IsOpen && progress <= 0.001 {
		return layout.Dimensions{}
	}

	if s.focusCustomCat {
		s.focusCustomCat = false
		gtx.Execute(key.FocusCmd{Tag: &s.CustomCatEditor})
	}

	editorFocused := gtx.Focused(&s.BenfEditor) || gtx.Focused(&s.NotesEditor) || gtx.Focused(&s.CustomCatEditor)

	// Handle Editor Submit events
	for {
		ev, ok := s.CustomCatEditor.Update(gtx)
		if !ok {
			break
		}
		if _, isSub := ev.(widget.SubmitEvent); isSub {
			s.commitCustomCategory()
			gtx.Execute(op.InvalidateCmd{})
		}
	}
	for {
		ev, ok := s.BenfEditor.Update(gtx)
		if !ok {
			break
		}
		if _, isSub := ev.(widget.SubmitEvent); isSub {
			s.trySubmit(onSubmit)
			gtx.Execute(op.InvalidateCmd{})
		}
	}
	for {
		ev, ok := s.NotesEditor.Update(gtx)
		if !ok {
			break
		}
		if _, isSub := ev.(widget.SubmitEvent); isSub {
			s.trySubmit(onSubmit)
			gtx.Execute(op.InvalidateCmd{})
		}
	}

	// Back (Android) and Escape (desktop) close the sheet; Return submits when
	// no text editor is focused.
	if s.IsOpen && allowBack {
		filters := []event.Filter{
			key.Filter{Name: key.NameBack},
			key.Filter{Name: key.NameEscape},
		}
		if !editorFocused {
			filters = append(filters, key.Filter{Name: key.NameReturn}, key.Filter{Name: key.NameEnter})
		}
		for {
			ev, ok := gtx.Event(filters...)
			if !ok {
				break
			}
			e, ok := ev.(key.Event)
			if !ok || e.State != key.Press {
				continue
			}
			switch e.Name {
			case key.NameBack, key.NameEscape:
				if s.addingCat {
					s.addingCat = false
				} else {
					s.Close()
				}
				gtx.Execute(op.InvalidateCmd{})
			case key.NameReturn, key.NameEnter:
				if !editorFocused {
					s.trySubmit(onSubmit)
					gtx.Execute(op.InvalidateCmd{})
				}
			}
		}
	}

	if s.CloseBtn.Clicked(gtx) || s.scrim.Clicked(gtx) {
		s.Close()
		gtx.Execute(op.InvalidateCmd{})
	}

	if s.TypeExpenseBtn.Clicked(gtx) && s.Type != models.TypeExpense {
		s.setType(models.TypeExpense, "")
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.TypeIncomeBtn.Clicked(gtx) && s.Type != models.TypeIncome {
		s.setType(models.TypeIncome, "")
		gtx.Execute(op.InvalidateCmd{})
	}

	if s.AccountBankBtn.Clicked(gtx) {
		s.Account = models.AccountBank
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.AccountCashBtn.Clicked(gtx) {
		s.Account = models.AccountCash
		gtx.Execute(op.InvalidateCmd{})
	}

	if s.TodayBtn.Clicked(gtx) {
		s.Date = today()
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.YesterdayBtn.Clicked(gtx) {
		s.Date = today().AddDate(0, 0, -1)
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.PrevDayBtn.Clicked(gtx) {
		s.Date = s.Date.AddDate(0, 0, -1)
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.NextDayBtn.Clicked(gtx) && s.Date.Before(today()) {
		s.Date = s.Date.AddDate(0, 0, 1)
		gtx.Execute(op.InvalidateCmd{})
	}

	if s.NewCatBtn.Clicked(gtx) {
		s.addingCat = !s.addingCat
		if s.addingCat {
			s.focusCustomCat = true
		}
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.SaveCatBtn.Clicked(gtx) {
		s.commitCustomCategory()
		gtx.Execute(op.InvalidateCmd{})
	}
	if s.CancelCatBtn.Clicked(gtx) {
		s.addingCat = false
		s.CustomCatEditor.SetText("")
		gtx.Execute(op.InvalidateCmd{})
	}

	for i, c := range s.cats {
		if s.CatBtns[i].Clicked(gtx) {
			s.Category = c
			gtx.Execute(op.InvalidateCmd{})
		}
	}

	for i, b := range s.benfs {
		if s.BenfChipBtns[i].Clicked(gtx) {
			s.BenfEditor.SetText(b)
			gtx.Execute(op.InvalidateCmd{})
		}
	}

	if s.SubmitBtn.Clicked(gtx) {
		s.trySubmit(onSubmit)
		gtx.Execute(op.InvalidateCmd{})
	}

	easedProgress := EaseOutCubic(progress)

	// Backdrop scrim with smooth alpha fade
	scrimAlpha := uint8(float32(0xB0) * easedProgress)
	if scrimAlpha > 0 {
		scrimPaint := color.NRGBA{A: scrimAlpha}
		gtx.Constraints.Min = gtx.Constraints.Max
		s.scrim.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			size := gtx.Constraints.Max
			paint.FillShape(gtx.Ops, scrimPaint, clip.Rect{Max: size}.Op())
			return layout.Dimensions{Size: size}
		})
	}

	acceptKeypadKeys := s.IsOpen && allowBack && !editorFocused

	// Respect safe-area & soft-keyboard insets
	return layout.Inset{
		Top:    insets.Top,
		Bottom: insets.Bottom,
		Left:   insets.Left,
		Right:  insets.Right,
	}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
		maxHeight := gtx.Constraints.Max.Y * 94 / 100
		if maxHeight < 1 {
			maxHeight = gtx.Constraints.Max.Y
		}
		offsetY := int(float32(maxHeight) * (1.0 - easedProgress))

		return layout.S.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
			// Cap sheet width on wide screens while keeping full width on phones.
			maxW := gtx.Dp(theme.MaxAppWidth)
			if gtx.Constraints.Max.X > maxW {
				gtx.Constraints.Max.X = maxW
			}
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			gtx.Constraints.Max.Y = maxHeight

			trans := op.Offset(image.Pt(0, offsetY)).Push(gtx.Ops)
			defer trans.Pop()

			return s.sheet.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return theme.CardBordered(gtx, theme.ColorSurface, theme.ColorBorder, unit.Dp(24), func(gtx layout.Context) layout.Dimensions {
					return layout.UniformInset(unit.Dp(16)).Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						return s.layoutSheet(gtx, th, acceptKeypadKeys, onSubmit)
					})
				})
			})
		})
	})
}

func (s *QuickAddSheet) layoutSheet(
	gtx layout.Context,
	th *theme.Theme,
	acceptKeypadKeys bool,
	onSubmit func(tx models.Transaction) error,
) layout.Dimensions {
	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		// Sticky Header
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Inset{Bottom: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						txt := "Add Transaction"
						if s.EditingID != "" {
							txt = "Edit Transaction"
						}
						return theme.BoldLabel(th, unit.Sp(17), theme.ColorTextPrimary, txt).Layout(gtx)
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						btn := material.IconButton(th.Theme, &s.CloseBtn, theme.IconClose, "Close")
						btn.Background = theme.ColorSurfaceElevated
						btn.Color = theme.ColorTextMuted
						btn.Size = unit.Dp(18)
						btn.Inset = layout.UniformInset(unit.Dp(8))
						return btn.Layout(gtx)
					}),
				)
			})
		}),

		// Scrollable Form + Keypad Body
		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			return s.layoutScrollBody(gtx, th, acceptKeypadKeys)
		}),

		// Sticky Error + Submit Footer
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Inset{Top: unit.Dp(10)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						if s.ErrMsg == "" {
							return layout.Dimensions{}
						}
						lbl := material.Caption(th.Theme, s.ErrMsg)
						lbl.Color = theme.ColorExpense
						lbl.TextSize = unit.Sp(12)
						return layout.Inset{Bottom: unit.Dp(6)}.Layout(gtx, lbl.Layout)
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						gtx.Constraints.Min.X = gtx.Constraints.Max.X
						submitText := "Save Expense"
						submitBg := theme.ColorExpense
						if s.Type == models.TypeIncome {
							submitText = "Save Income"
							submitBg = theme.ColorIncome
						}
						if s.EditingID != "" {
							submitText = "Save Changes"
						}
						btn := material.Button(th.Theme, &s.SubmitBtn, submitText)
						btn.Background = submitBg
						btn.Color = theme.ColorTextPrimary
						btn.Font.Weight = font.SemiBold
						btn.CornerRadius = unit.Dp(14)
						btn.TextSize = unit.Sp(15)
						btn.Inset = layout.Inset{Top: unit.Dp(13), Bottom: unit.Dp(13)}
						return btn.Layout(gtx)
					}),
				)
			})
		}),
	)
}

func (s *QuickAddSheet) layoutScrollBody(gtx layout.Context, th *theme.Theme, acceptKeypadKeys bool) layout.Dimensions {
	gap := func(dp unit.Dp) layout.Widget { return layout.Spacer{Height: dp}.Layout }

	rows := []layout.Widget{
		// Type Segmented Switch: Expense vs Income
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return theme.CardBordered(gtx, theme.ColorSurfaceElevated, theme.ColorBorder, unit.Dp(12), func(gtx layout.Context) layout.Dimensions {
				return layout.UniformInset(unit.Dp(4)).Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
						layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
							return theme.Segment(gtx, th, &s.TypeExpenseBtn, "Expense", s.Type == models.TypeExpense, theme.ColorExpense)
						}),
						layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
						layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
							return theme.Segment(gtx, th, &s.TypeIncomeBtn, "Income", s.Type == models.TypeIncome, theme.ColorIncome)
						}),
					)
				})
			})
		},
		gap(10),

		// Live Amount Display
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			border := theme.ColorBorder
			if s.ErrMsg != "" {
				border = theme.ColorExpense
			}
			return theme.CardBordered(gtx, theme.ColorSurfaceElevated, border, unit.Dp(14), func(gtx layout.Context) layout.Dimensions {
				return layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12), Left: unit.Dp(16), Right: unit.Dp(16)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					gtx.Constraints.Min.X = gtx.Constraints.Max.X
					col := theme.ColorExpense
					if s.Type == models.TypeIncome {
						col = theme.ColorIncome
					}
					if s.AmountStr == "" {
						col = theme.ColorTextDim
					}
					lbl := theme.BoldLabel(th, unit.Sp(28), col, "৳ "+theme.FormatInputGrouping(s.AmountStr))
					lbl.MaxLines = 1
					return lbl.Layout(gtx)
				})
			})
		},
		gap(10),

		// Category chips (+ New button at the front)
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			total := len(s.cats) + 1
			return s.CatList.Layout(gtx, total, func(gtx layout.Context, i int) layout.Dimensions {
				if i == len(s.cats) {
					return theme.Pill(gtx, th, &s.NewCatBtn, "+ New", s.addingCat, theme.ColorPrimary, unit.Sp(12))
				}
				return layout.Inset{Right: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return theme.Pill(gtx, th, &s.CatBtns[i], s.cats[i], s.Category == s.cats[i], theme.ColorPrimary, unit.Sp(12))
				})
			})
		},

		// Inline Custom Category Input
		func(gtx layout.Context) layout.Dimensions {
			if !s.addingCat {
				return layout.Dimensions{}
			}
			return layout.Inset{Top: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
					layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
						return theme.TextField(gtx, th, &s.CustomCatEditor, "New category name")
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						btn := material.Button(th.Theme, &s.SaveCatBtn, "Add")
						btn.Background = theme.ColorPrimary
						btn.Color = theme.ColorTextPrimary
						btn.CornerRadius = unit.Dp(10)
						btn.TextSize = unit.Sp(12)
						btn.Inset = layout.Inset{Top: unit.Dp(12), Bottom: unit.Dp(12), Left: unit.Dp(14), Right: unit.Dp(14)}
						return btn.Layout(gtx)
					}),
					layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						btn := material.IconButton(th.Theme, &s.CancelCatBtn, theme.IconClose, "Cancel")
						btn.Background = theme.ColorSurfaceElevated
						btn.Color = theme.ColorTextMuted
						btn.Size = unit.Dp(16)
						btn.Inset = layout.UniformInset(unit.Dp(10))
						return btn.Layout(gtx)
					}),
				)
			})
		},
		gap(10),

		// Payee & recent payee suggestions
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			hint := "Paid to (optional)"
			if s.Type == models.TypeIncome {
				hint = "Received from (optional)"
			}
			return theme.TextField(gtx, th, &s.BenfEditor, hint)
		},
		func(gtx layout.Context) layout.Dimensions {
			if len(s.benfs) == 0 {
				return layout.Dimensions{}
			}
			return layout.Inset{Top: unit.Dp(8)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return s.BenfList.Layout(gtx, len(s.benfs), func(gtx layout.Context, i int) layout.Dimensions {
					return layout.Inset{Right: unit.Dp(6)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						active := strings.EqualFold(strings.TrimSpace(s.BenfEditor.Text()), s.benfs[i])
						return theme.Pill(gtx, th, &s.BenfChipBtns[i], s.benfs[i], active, theme.ColorPrimary, unit.Sp(11))
					})
				})
			})
		},
		gap(8),

		// Notes
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return theme.TextField(gtx, th, &s.NotesEditor, "Note (optional)")
		},
		gap(10),

		// Date Selector: chevrons + Today/Yesterday shortcuts
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			canNext := s.Date.Before(today())
			return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle}.Layout(gtx,
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					btn := material.IconButton(th.Theme, &s.PrevDayBtn, theme.IconChevronLeft, "Previous Day")
					btn.Background = theme.ColorSurfaceElevated
					btn.Color = theme.ColorTextPrimary
					btn.Size = unit.Dp(18)
					btn.Inset = layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(10), Right: unit.Dp(10)}
					return btn.Layout(gtx)
				}),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
						lbl := theme.MediumLabel(th, unit.Sp(13), theme.ColorTextPrimary, theme.FormatDateDisplay(s.Date.Format("2006-01-02"))+" · "+s.Date.Format("Mon"))
						lbl.MaxLines = 1
						return lbl.Layout(gtx)
					})
				}),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					ngtx := gtx
					if !canNext {
						ngtx = gtx.Disabled()
					}
					btn := material.IconButton(th.Theme, &s.NextDayBtn, theme.IconChevronRight, "Next Day")
					btn.Background = theme.ColorSurfaceElevated
					btn.Color = theme.ColorTextPrimary
					if !canNext {
						btn.Background = theme.ColorSurface
						btn.Color = theme.ColorTextDim
					}
					btn.Size = unit.Dp(18)
					btn.Inset = layout.Inset{Top: unit.Dp(8), Bottom: unit.Dp(8), Left: unit.Dp(10), Right: unit.Dp(10)}
					return btn.Layout(ngtx)
				}),
				layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return theme.Pill(gtx, th, &s.TodayBtn, "Today", s.Date.Equal(today()), theme.ColorPrimary, unit.Sp(12))
				}),
				layout.Rigid(layout.Spacer{Width: unit.Dp(6)}.Layout),
				layout.Rigid(func(gtx layout.Context) layout.Dimensions {
					return theme.Pill(gtx, th, &s.YesterdayBtn, "Yest.", s.Date.Equal(today().AddDate(0, 0, -1)), theme.ColorPrimary, unit.Sp(12))
				}),
			)
		},
		gap(10),

		// Account Toggle: Bank vs Cash
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Flex{Axis: layout.Horizontal}.Layout(gtx,
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return theme.Segment(gtx, th, &s.AccountBankBtn, "Bank / MFS", s.Account == models.AccountBank, theme.ColorPrimary)
				}),
				layout.Rigid(layout.Spacer{Width: unit.Dp(8)}.Layout),
				layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
					return theme.Segment(gtx, th, &s.AccountCashBtn, "Cash", s.Account == models.AccountCash, theme.ColorIncome)
				}),
			)
		},
		gap(10),

		// Embedded Numeric Keypad
		func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return s.Keypad.Layout(gtx, th, s.AmountStr, acceptKeypadKeys, func(newVal string) {
				s.AmountStr = newVal
				s.ErrMsg = ""
			})
		},
	}

	return material.List(th.Theme, &s.Body).Layout(gtx, len(rows), func(gtx layout.Context, i int) layout.Dimensions {
		gtx.Constraints.Min.X = gtx.Constraints.Max.X
		return rows[i](gtx)
	})
}
