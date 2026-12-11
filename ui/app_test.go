package ui

import (
	"path/filepath"
	"testing"

	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/db"
	"github.com/shakilnwz/wallet/ui/components"
)

func TestAppDeleteAllReportsToSnackbarAndReloads(t *testing.T) {
	database, err := db.Open(filepath.Join(t.TempDir(), "app.db"))
	if err != nil {
		t.Fatal(err)
	}
	defer database.Close()

	_, err = database.AddTransaction(models.Transaction{
		Date:    "2026-11-01",
		Type:    models.TypeExpense,
		Benf:    "Coffee",
		ExpCat:  "Food & Dining",
		Amount:  200_00,
		Account: models.AccountCash,
	})
	if err != nil {
		t.Fatal(err)
	}

	a := NewApp(database)
	a.deleteAll()

	if a.Snackbar.Len() == 0 {
		t.Fatal("expected Snackbar notification after deleteAll")
	}
	if a.SyncView.StatusMsg != "" {
		t.Errorf("SyncView.StatusMsg should remain empty on Settings deleteAll, got %q", a.SyncView.StatusMsg)
	}
	if a.SyncStats.ActiveRecords != 0 {
		t.Errorf("ActiveRecords = %d, want 0", a.SyncStats.ActiveRecords)
	}
}

func TestAppLedgerFilterAndOverallSummarySeparation(t *testing.T) {
	database, err := db.Open(filepath.Join(t.TempDir(), "filter.db"))
	if err != nil {
		t.Fatal(err)
	}
	defer database.Close()

	_, _ = database.AddTransaction(models.Transaction{
		Date: "2026-10-01", Type: models.TypeIncome, Benf: "Salary", ExpCat: "Salary", Amount: 50000_00, Account: models.AccountBank,
	})
	_, _ = database.AddTransaction(models.Transaction{
		Date: "2026-11-02", Type: models.TypeExpense, Benf: "Tea Stall", ExpCat: "Food & Dining", Amount: 50_00, Account: models.AccountCash,
	})

	a := NewApp(database)
	a.SelectedMonth = "2026-11"
	a.ReloadData()

	// Period summary reflects only 2026-11; Overall summary retains 2026-10 Bank balance too.
	if a.AccountSummary.TotalIncome != 0 || a.AccountSummary.TotalExpense != 50_00 {
		t.Errorf("unexpected period summary: %+v", a.AccountSummary)
	}
	if a.OverallSummary.BankBalance != 50000_00 || a.OverallSummary.CashBalance != -50_00 {
		t.Errorf("unexpected overall holdings: %+v", a.OverallSummary)
	}

	// Category drilldown from Insights filters Ledger without affecting HomeTransactions.
	a.openCategoryInLedger("Food & Dining", models.TypeExpense)
	if a.CurrentTab != components.TabLedger {
		t.Errorf("CurrentTab = %v, want TabLedger", a.CurrentTab)
	}
	if len(a.Transactions) != 1 || a.Transactions[0].Benf != "Tea Stall" {
		t.Errorf("filtered Transactions = %+v", a.Transactions)
	}
}
