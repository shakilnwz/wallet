package ui

import (
	"fmt"
	"image"
	"os"
	"path/filepath"
	"slices"
	stdsync "sync"
	"time"

	"gioui.org/app"
	"gioui.org/io/event"
	"gioui.org/io/key"
	"gioui.org/layout"
	"gioui.org/op"
	"gioui.org/op/paint"
	"gioui.org/unit"
	"gioui.org/widget"
	"gioui.org/widget/material"
	"github.com/shakilnwz/wallet/core/models"
	"github.com/shakilnwz/wallet/db"
	"github.com/shakilnwz/wallet/sync"
	"github.com/shakilnwz/wallet/ui/components"
	"github.com/shakilnwz/wallet/ui/theme"
)

const (
	syncPort        = 8080
	metaLastPeerKey = "last_peer_addr"
)

type App struct {
	Theme    *theme.Theme
	Database *db.DB

	CurrentTab    components.Tab
	SelectedMonth string // YYYY-MM or 'all'
	Months        []string

	HomeTransactions []models.Transaction
	Transactions     []models.Transaction
	AccountSummary   *models.AccountSummary // Selected period cashflow
	OverallSummary   *models.AccountSummary // All-time account holdings
	MonthlySummary   *models.MonthlySummary
	SyncStats        models.SyncStats
	LocalIP          string

	// Ledger filter state
	LedgerType    string
	LedgerAccount string
	LedgerSearch  string

	// Components
	Header        components.Header
	NavDrawer     components.NavDrawer
	MonthSelector components.MonthSelector
	HeroCard      components.HeroCard
	LedgerFilter  components.LedgerFilter
	TxList        components.TxList
	BottomNav     components.BottomNav
	QuickAddSheet components.QuickAddSheet
	AnalyticsView components.AnalyticsView
	SyncView      components.SyncView
	SettingsView  components.SettingsView
	Snackbar      components.Snackbar

	// Home screen shortcuts
	HomeViewAllBtn widget.Clickable

	// Sync
	SyncServer *sync.Server
	SyncClient *sync.Client

	// Invalidate wakes the event loop for a redraw. It is safe to call from
	// any goroutine. Set by main before the first frame.
	Invalidate func()

	mu      stdsync.Mutex
	pending []func() // UI updates queued by background goroutines
}

func NewApp(database *db.DB) *App {
	th := theme.NewTheme()
	curMonth := time.Now().Format("2006-01")

	a := &App{
		Theme:         th,
		Database:      database,
		CurrentTab:    components.TabHome,
		SelectedMonth: curMonth,
		SyncServer:    sync.NewServer(database),
		SyncClient:    sync.NewClient(),
	}
	a.QuickAddSheet.Categories = a.categoriesFor
	a.QuickAddSheet.Beneficiaries = a.beneficiariesFor
	a.SyncServer.OnMerge = func() {
		a.post(func() {
			a.ReloadData()
			a.Snackbar.Show("Received changes from another device", false, 3*time.Second, "", nil)
		})
	}

	if lastPeer, err := database.GetMeta(metaLastPeerKey); err == nil && lastPeer != "" {
		a.SyncView.PeerAddrEditor.SetText(lastPeer)
	}

	a.ReloadData()
	return a
}

// post queues f to run on the UI goroutine at the start of the next frame.
func (a *App) post(f func()) {
	a.mu.Lock()
	a.pending = append(a.pending, f)
	a.mu.Unlock()
	if a.Invalidate != nil {
		a.Invalidate()
	}
}

func (a *App) runPending() {
	a.mu.Lock()
	fs := a.pending
	a.pending = nil
	a.mu.Unlock()
	for _, f := range fs {
		f()
	}
}

func (a *App) showError(prefix string, err error) {
	a.Snackbar.Show(fmt.Sprintf("%s: %v", prefix, err), true, 6*time.Second, "", nil)
}

// categoriesFor lists the user's most used categories for a type first,
// followed by any built-in defaults not already present.
func (a *App) categoriesFor(t models.TransactionType) []string {
	recent, err := a.Database.GetRecentCategories(t)
	if err != nil {
		a.showError("Couldn't load categories", err)
	}
	cats := slices.Clone(recent)
	for _, c := range components.DefaultCategories(t) {
		if !slices.Contains(cats, c) {
			cats = append(cats, c)
		}
	}
	return cats
}

func (a *App) beneficiariesFor(t models.TransactionType) []string {
	recent, err := a.Database.GetRecentBeneficiaries(t)
	if err != nil {
		return nil
	}
	return recent
}

// ReloadData refreshes everything shown on screen from the database. On
// error the previous values are kept and the error is shown.
func (a *App) ReloadData() {
	var firstErr error
	keep := func(err error) bool {
		if err != nil && firstErr == nil {
			firstErr = err
		}
		return err == nil
	}

	if months, err := a.Database.GetAvailableMonths(); keep(err) {
		a.Months = months
	}

	monthParam := a.SelectedMonth
	if a.SelectedMonth == "all" {
		monthParam = ""
	}

	if txs, err := a.Database.GetTransactions(db.QueryFilter{Month: monthParam}); keep(err) {
		a.HomeTransactions = txs
	}
	if a.LedgerType == "" && a.LedgerAccount == "" && a.LedgerSearch == "" {
		a.Transactions = a.HomeTransactions
	} else if txs, err := a.Database.GetTransactions(db.QueryFilter{
		Month:   monthParam,
		Type:    a.LedgerType,
		Account: a.LedgerAccount,
		Search:  a.LedgerSearch,
	}); keep(err) {
		a.Transactions = txs
	}

	if s, err := a.Database.GetAccountSummary(monthParam); keep(err) {
		a.AccountSummary = s
	}
	if s, err := a.Database.GetAccountSummary(""); keep(err) {
		a.OverallSummary = s
	}
	if s, err := a.Database.GetMonthlySummary(a.SelectedMonth); keep(err) {
		a.MonthlySummary = s
	}
	a.SyncStats = a.Database.GetSyncStats()
	a.LocalIP = sync.LocalIP()

	if firstErr != nil {
		a.showError("Couldn't load data", firstErr)
	}
	if a.Invalidate != nil {
		a.Invalidate()
	}
}

func (a *App) saveTransaction(tx models.Transaction) error {
	var err error
	if tx.ID != "" {
		err = a.Database.UpdateTransaction(tx)
	} else {
		_, err = a.Database.AddTransaction(tx)
	}
	if err != nil {
		a.showError("Couldn't save", err)
		return err
	}
	if a.SelectedMonth != "all" && len(tx.Date) >= 7 {
		a.SelectedMonth = tx.Date[:7]
	}
	a.ReloadData()
	return nil
}

func (a *App) deleteTransaction(tx models.Transaction) {
	if err := a.Database.SoftDeleteTransaction(tx.ID); err != nil {
		a.showError("Couldn't delete", err)
		return
	}
	a.ReloadData()
	label := tx.Benf
	if label == "" {
		label = tx.ExpCat
	}
	a.Snackbar.Show("Deleted "+label, false, 5*time.Second, "Undo", func() {
		if err := a.Database.RestoreTransaction(tx.ID); err != nil {
			a.showError("Couldn't restore", err)
		}
		a.ReloadData()
	})
}

// startSync runs a two-way sync in the background so the UI stays responsive.
func (a *App) startSync(peer string) {
	if a.SyncView.Syncing {
		return
	}
	_ = a.Database.SetMeta(metaLastPeerKey, peer)
	a.SyncView.Syncing = true
	a.SyncView.SetStatus("Syncing with "+peer+"...", false)
	if a.Invalidate != nil {
		a.Invalidate()
	}

	go func() {
		pIns, pUpd, sIns, sUpd, err := a.SyncClient.FullTwoWaySync(peer, a.Database)
		a.post(func() {
			a.SyncView.Syncing = false
			if err != nil {
				a.SyncView.SetStatus(fmt.Sprintf("Sync failed: %v", err), true)
				return
			}
			a.SyncView.SetStatus(fmt.Sprintf("Synced. Received %d new, %d updated. Sent %d new, %d updated.", pIns, pUpd, sIns, sUpd), false)
			a.ReloadData()
		})
	}()
}

func (a *App) toggleServer() {
	if a.SyncServer.IsRunning() {
		if err := a.SyncServer.Stop(); err != nil {
			a.showError("Couldn't stop server", err)
		}
	} else {
		if _, err := a.SyncServer.Start(syncPort); err != nil {
			a.showError("Couldn't start server", err)
		}
	}
	a.LocalIP = sync.LocalIP()
	if a.Invalidate != nil {
		a.Invalidate()
	}
}

func (a *App) deleteAll() {
	n, err := a.Database.ClearAllData()
	if err != nil {
		a.showError("Delete failed", err)
	} else {
		a.Snackbar.Show(fmt.Sprintf("Deleted %d transactions (syncs to paired devices)", n), false, 5*time.Second, "", nil)
	}
	a.ReloadData()
}

func (a *App) saveCSVExport() {
	csvData, err := a.Database.ExportCSV()
	if err != nil {
		a.showError("Export failed", err)
		return
	}

	dir := ""
	if home, err := os.UserHomeDir(); err == nil && home != "" {
		dl := filepath.Join(home, "Downloads")
		if info, err := os.Stat(dl); err == nil && info.IsDir() {
			dir = dl
		}
	}
	if dir == "" {
		cfg, err := os.UserConfigDir()
		if err != nil {
			a.showError("Export failed", err)
			return
		}
		dir = filepath.Join(cfg, "wallet", "exports")
		if err := os.MkdirAll(dir, 0700); err != nil {
			a.showError("Export failed", err)
			return
		}
	}

	name := fmt.Sprintf("wallet-export-%s.csv", time.Now().Format("20060102-150405"))
	outPath := filepath.Join(dir, name)
	if err := os.WriteFile(outPath, []byte(csvData), 0600); err != nil {
		a.showError("Export failed", err)
		return
	}
	a.Snackbar.Show("Saved "+outPath, false, 5*time.Second, "", nil)
}

func (a *App) selectTab(t components.Tab) {
	a.CurrentTab = t
	if t == components.TabSync || t == components.TabSettings {
		a.SyncStats = a.Database.GetSyncStats()
		a.LocalIP = sync.LocalIP()
	}
	if a.Invalidate != nil {
		a.Invalidate()
	}
}

func (a *App) selectMonth(m string) {
	a.SelectedMonth = m
	a.ReloadData()
}

func (a *App) openCategoryInLedger(cat string, typ models.TransactionType) {
	a.LedgerSearch = cat
	a.LedgerFilter.SetSearch(cat)
	a.LedgerType = string(typ)
	a.LedgerAccount = ""
	a.LedgerFilter.ShowFilters = true
	a.selectTab(components.TabLedger)
	a.ReloadData()
}

func (a *App) handleGlobalShortcuts(gtx layout.Context) {
	if gtx.Focused(&a.LedgerFilter.SearchEditor) || gtx.Focused(&a.SyncView.PeerAddrEditor) {
		return
	}
	filters := []event.Filter{
		key.Filter{Required: key.ModShortcut, Name: "N"},
		key.Filter{Required: key.ModShortcut, Name: "F"},
		key.Filter{Required: key.ModShortcut, Name: "1"},
		key.Filter{Required: key.ModShortcut, Name: "2"},
		key.Filter{Required: key.ModShortcut, Name: "3"},
		key.Filter{Required: key.ModShortcut, Name: "4"},
		key.Filter{Required: key.ModShortcut, Name: "5"},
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
		case "N":
			a.QuickAddSheet.Open()
			gtx.Execute(op.InvalidateCmd{})
		case "F":
			a.selectTab(components.TabLedger)
			a.LedgerFilter.FocusSearch()
			gtx.Execute(op.InvalidateCmd{})
		case "1":
			a.selectTab(components.TabHome)
		case "2":
			a.selectTab(components.TabLedger)
		case "3":
			a.selectTab(components.TabInsights)
		case "4":
			a.selectTab(components.TabSync)
		case "5":
			a.selectTab(components.TabSettings)
		}
	}
}

// Shutdown stops background services. Call it before closing the database.
func (a *App) Shutdown() {
	_ = a.SyncServer.Stop()
}

func (a *App) Layout(gtx layout.Context, insets app.Insets) layout.Dimensions {
	a.runPending()

	// 1. Fill Background with OLED Black
	paint.Fill(gtx.Ops, theme.ColorBackground)
	gtx.Constraints.Min = gtx.Constraints.Max

	modalOpen := a.NavDrawer.IsOpen || a.QuickAddSheet.IsOpen
	if !modalOpen {
		a.handleGlobalShortcuts(gtx)
	}

	mainCtx := gtx
	if modalOpen {
		mainCtx = gtx.Disabled()
	}

	return layout.Stack{}.Layout(gtx,
		layout.Expanded(func(gtx layout.Context) layout.Dimensions {
			return layout.Inset{
				Top:    insets.Top,
				Bottom: insets.Bottom,
				Left:   insets.Left,
				Right:  insets.Right,
			}.Layout(mainCtx, func(gtx layout.Context) layout.Dimensions {
				return layout.Center.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					maxW := gtx.Dp(theme.MaxAppWidth)
					if gtx.Constraints.Max.X > maxW {
						gtx.Constraints.Max.X = maxW
					}
					gtx.Constraints.Min.X = gtx.Constraints.Max.X
					return a.layoutMain(gtx)
				})
			})
		}),
		layout.Expanded(func(gtx layout.Context) layout.Dimensions {
			allowBack := a.NavDrawer.IsOpen && !a.QuickAddSheet.IsOpen
			return a.NavDrawer.Layout(gtx, a.Theme, insets, allowBack, a.CurrentTab, a.LocalIP, a.SyncStats.ActiveRecords, a.selectTab)
		}),
		layout.Expanded(func(gtx layout.Context) layout.Dimensions {
			return a.QuickAddSheet.Layout(gtx, a.Theme, insets, a.QuickAddSheet.IsOpen, a.saveTransaction)
		}),
		layout.Expanded(func(gtx layout.Context) layout.Dimensions {
			return layout.S.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				maxW := gtx.Dp(theme.MaxAppWidth)
				if gtx.Constraints.Max.X > maxW {
					gtx.Constraints.Max.X = maxW
				}
				gtx.Constraints.Min = image.Point{}
				return layout.Inset{
					Left:   theme.Gutter,
					Right:  theme.Gutter,
					Bottom: unit.Dp(92) + insets.Bottom,
				}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
					return a.Snackbar.Layout(gtx, a.Theme)
				})
			})
		}),
	)
}

func (a *App) layoutMain(gtx layout.Context) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		// Top App Bar
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			title := "Wallet"
			sub := "Dashboard"
			switch a.CurrentTab {
			case components.TabLedger:
				title = "Ledger"
				sub = "Transactions & Search"
			case components.TabInsights:
				title = "Insights"
				sub = "Spending & Income Analytics"
			case components.TabSync:
				title = "P2P Sync"
				sub = "Local Wi-Fi Network"
			case components.TabSettings:
				title = "Data & Settings"
				sub = "Backup & Database"
			}

			return a.Header.Layout(gtx, a.Theme,
				title,
				sub,
				"",
				a.SyncServer.IsRunning(),
				a.SyncServer.Port(),
				func() { a.selectTab(components.TabSync) },
				a.ReloadData,
				nil,
			)
		}),

		// Main Active Screen Content
		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			switch a.CurrentTab {
			case components.TabHome:
				return a.layoutHomeScreen(gtx)
			case components.TabLedger:
				return a.layoutLedgerScreen(gtx)
			case components.TabInsights:
				return a.layoutInsightsScreen(gtx)
			case components.TabSync:
				return a.SyncView.Layout(gtx, a.Theme, a.LocalIP, a.SyncServer.IsRunning(), a.SyncServer.Port(),
					a.toggleServer,
					a.startSync,
					func(msg string) {
						a.Snackbar.Show(msg, false, 2500*time.Millisecond, "", nil)
					},
				)
			case components.TabSettings:
				return a.SettingsView.Layout(gtx, a.Theme, a.SyncStats,
					a.saveCSVExport,
					a.Database.ExportCSV,
					func(msg string) {
						a.Snackbar.Show(msg, false, 3*time.Second, "", nil)
					},
					a.deleteAll,
				)
			}
			return layout.Dimensions{}
		}),

		// Bottom Thumb Navigation
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			openAdd := func() {
				a.NavDrawer.Close()
				a.QuickAddSheet.Open()
			}
			return a.BottomNav.Layout(gtx, a.Theme, a.CurrentTab, a.selectTab, openAdd, a.NavDrawer.Toggle)
		}),
	)
}

// layoutHomeScreen renders the dashboard overview and 5 most recent entries.
func (a *App) layoutHomeScreen(gtx layout.Context) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	if a.HomeViewAllBtn.Clicked(gtx) {
		a.selectTab(components.TabLedger)
		gtx.Execute(op.InvalidateCmd{})
	}

	recentTxs := a.HomeTransactions
	if len(recentTxs) > 5 {
		recentTxs = recentTxs[:5]
	}

	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return a.HeroCard.Layout(gtx, a.Theme, a.AccountSummary, a.OverallSummary, a.SelectedMonth, a.Months, &a.MonthSelector, a.selectMonth)
		}),

		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return layout.Inset{Left: theme.Gutter, Right: theme.Gutter, Top: unit.Dp(2), Bottom: unit.Dp(6)}.Layout(gtx, func(gtx layout.Context) layout.Dimensions {
				gtx.Constraints.Min.X = gtx.Constraints.Max.X
				return layout.Flex{Axis: layout.Horizontal, Alignment: layout.Middle, Spacing: layout.SpaceBetween}.Layout(gtx,
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						lbl := theme.MediumLabel(a.Theme, unit.Sp(12), theme.ColorTextMuted, "RECENT ACTIVITY")
						return lbl.Layout(gtx)
					}),
					layout.Rigid(func(gtx layout.Context) layout.Dimensions {
						btn := material.Button(a.Theme.Theme, &a.HomeViewAllBtn, "See All")
						btn.Background = theme.ColorSurface
						btn.Color = theme.ColorPrimary
						btn.CornerRadius = unit.Dp(8)
						btn.TextSize = unit.Sp(12)
						btn.Inset = layout.Inset{Top: unit.Dp(7), Bottom: unit.Dp(7), Left: unit.Dp(14), Right: unit.Dp(14)}
						return btn.Layout(gtx)
					}),
				)
			})
		}),

		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return a.TxList.Layout(gtx, a.Theme, recentTxs, "", "", a.QuickAddSheet.OpenEdit, a.deleteTransaction)
		}),
	)
}

// layoutLedgerScreen renders the filtered transaction register with month filter & search.
func (a *App) layoutLedgerScreen(gtx layout.Context) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	var netPaisa int64
	for _, tx := range a.Transactions {
		if tx.Type == models.TypeIncome {
			netPaisa += tx.Amount
		} else {
			netPaisa -= tx.Amount
		}
	}

	emptyTitle := "No Transactions Found"
	emptyHint := "Tap the (+) button below to log your first transaction."
	if a.LedgerSearch != "" || a.LedgerType != "" || a.LedgerAccount != "" {
		emptyTitle = "No Matching Transactions"
		emptyHint = "Try adjusting your search query or resetting filters."
	}

	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return a.MonthSelector.Layout(gtx, a.Theme, a.SelectedMonth, a.Months, a.selectMonth)
		}),
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return a.LedgerFilter.Layout(gtx, a.Theme, len(a.Transactions), netPaisa, a.LedgerType, a.LedgerAccount,
				func(q string) {
					a.LedgerSearch = q
					a.ReloadData()
				},
				func(typ string) {
					a.LedgerType = typ
					a.ReloadData()
				},
				func(acc string) {
					a.LedgerAccount = acc
					a.ReloadData()
				},
				func() {
					a.LedgerSearch = ""
					a.LedgerType = ""
					a.LedgerAccount = ""
					a.ReloadData()
				},
			)
		}),
		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return a.TxList.Layout(gtx, a.Theme, a.Transactions, emptyTitle, emptyHint, a.QuickAddSheet.OpenEdit, a.deleteTransaction)
		}),
	)
}

// layoutInsightsScreen renders spending/income analysis & account distribution.
func (a *App) layoutInsightsScreen(gtx layout.Context) layout.Dimensions {
	gtx.Constraints.Min.X = gtx.Constraints.Max.X

	return layout.Flex{Axis: layout.Vertical}.Layout(gtx,
		layout.Rigid(func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return a.MonthSelector.Layout(gtx, a.Theme, a.SelectedMonth, a.Months, a.selectMonth)
		}),
		layout.Flexed(1, func(gtx layout.Context) layout.Dimensions {
			gtx.Constraints.Min.X = gtx.Constraints.Max.X
			return a.AnalyticsView.Layout(gtx, a.Theme, a.MonthlySummary, a.OverallSummary, a.openCategoryInLedger)
		}),
	)
}
