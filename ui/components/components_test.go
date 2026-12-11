package components

import (
	"errors"
	"testing"
	"time"

	"github.com/shakilnwz/wallet/core/models"
)

func TestMonthSelectorNavWithEmptyCurrentMonth(t *testing.T) {
	var m MonthSelector
	available := []string{"2026-10", "2026-08"}
	cur := "2026-11"

	// When current month (2026-11) has no transactions yet, Prev should jump to 2026-10.
	prev, next, toggle := m.HandleNav("2026-11", available, cur)
	if prev != "2026-10" {
		t.Errorf("prev from 2026-11 = %q, want 2026-10", prev)
	}
	if next != "" {
		t.Errorf("next from 2026-11 = %q, want empty", next)
	}
	if toggle != "all" {
		t.Errorf("toggle from 2026-11 = %q, want all", toggle)
	}

	// From 2026-10, Prev skips missing 2026-09 to 2026-08, and Next returns to 2026-11.
	prev, next, _ = m.HandleNav("2026-10", available, cur)
	if prev != "2026-08" {
		t.Errorf("prev from 2026-10 = %q, want 2026-08", prev)
	}
	if next != "2026-11" {
		t.Errorf("next from 2026-10 = %q, want 2026-11", next)
	}

	// Toggling back from "all" should restore the last specific month (2026-10).
	prev, next, toggle = m.HandleNav("all", available, cur)
	if prev != "" || next != "" {
		t.Errorf("expected disabled arrows in all-time view, got prev=%q next=%q", prev, next)
	}
	if toggle != "2026-10" {
		t.Errorf("toggle from all = %q, want 2026-10", toggle)
	}
}

func TestKeypadOperations(t *testing.T) {
	var k Keypad

	if v, ok := k.ApplyDigit("0", 5); !ok || v != "5" {
		t.Errorf("ApplyDigit(0, 5) = %q, %v; want 5, true", v, ok)
	}
	if v, ok := k.ApplyDigit("12.34", 5); ok || v != "12.34" {
		t.Errorf("ApplyDigit(12.34, 5) = %q, %v; want unchanged, false", v, ok)
	}
	if v, ok := k.ApplyDot(""); !ok || v != "0." {
		t.Errorf("ApplyDot('') = %q, %v; want 0., true", v, ok)
	}
	if v, ok := k.ApplyDot("1.5"); ok || v != "1.5" {
		t.Errorf("ApplyDot('1.5') = %q, %v; want unchanged, false", v, ok)
	}
	if v, ok := k.ApplyBackspace("123"); !ok || v != "12" {
		t.Errorf("ApplyBackspace('123') = %q, %v; want 12, true", v, ok)
	}
	if v, ok := k.ApplyQuickAdd("50", 100); !ok || v != "150" {
		t.Errorf("ApplyQuickAdd('50', 100) = %q, %v; want 150, true", v, ok)
	}
}

func TestSnackbarQueue(t *testing.T) {
	var s Snackbar
	s.Show("First", false, 2*time.Second, "Undo", nil)
	s.Show("Second", false, 2*time.Second, "Undo", nil)
	if s.Len() != 2 {
		t.Fatalf("Len = %d, want 2", s.Len())
	}
	s.advance(time.Now())
	if s.Len() != 1 || s.queue[0].msg != "Second" {
		t.Fatalf("after advance: %+v", s.queue)
	}
}

func TestBuildTxListItemsGroupsByDate(t *testing.T) {
	txs := []models.Transaction{
		{ID: "1", Date: "2026-10-05", Type: models.TypeExpense, Amount: 500_00},
		{ID: "2", Date: "2026-10-05", Type: models.TypeIncome, Amount: 1200_00},
		{ID: "3", Date: "2026-10-04", Type: models.TypeExpense, Amount: 300_00},
	}
	items := buildTxListItems(txs)
	if len(items) != 5 {
		t.Fatalf("len(items) = %d, want 5 (2 headers + 3 rows)", len(items))
	}
	if !items[0].isHeader || items[0].date != "2026-10-05" || items[0].dayNet != 700_00 {
		t.Errorf("first header = %+v", items[0])
	}
	if !items[3].isHeader || items[3].date != "2026-10-04" || items[3].dayNet != -300_00 {
		t.Errorf("second header = %+v", items[3])
	}
}

func TestQuickAddSheetSubmitRetainsStateOnError(t *testing.T) {
	var s QuickAddSheet
	s.Open()
	s.AmountStr = "150"

	// Failing submit must keep sheet open and show error message.
	s.trySubmit(func(tx models.Transaction) error {
		return errors.New("disk full")
	})
	if !s.IsOpen {
		t.Fatal("expected sheet to remain open when onSubmit fails")
	}
	if s.ErrMsg != "disk full" {
		t.Errorf("ErrMsg = %q, want 'disk full'", s.ErrMsg)
	}

	// Successful submit closes sheet.
	var saved models.Transaction
	s.trySubmit(func(tx models.Transaction) error {
		saved = tx
		return nil
	})
	if s.IsOpen {
		t.Fatal("expected sheet to close after successful submit")
	}
	if saved.Amount != 150_00 {
		t.Errorf("saved.Amount = %d, want 15000", saved.Amount)
	}
}

func TestQuickAddSheetCustomCategory(t *testing.T) {
	var s QuickAddSheet
	s.Open()
	s.CustomCatEditor.SetText("Subscriptions")
	s.commitCustomCategory()
	if s.Category != "Subscriptions" {
		t.Errorf("Category = %q, want Subscriptions", s.Category)
	}
	if s.cats[0] != "Subscriptions" {
		t.Errorf("expected Subscriptions first in cats, got %v", s.cats)
	}
}
