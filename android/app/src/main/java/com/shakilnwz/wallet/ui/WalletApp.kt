package com.shakilnwz.wallet.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shakilnwz.wallet.ui.home.HomeScreen
import com.shakilnwz.wallet.ui.insights.InsightsScreen
import com.shakilnwz.wallet.ui.ledger.LedgerScreen
import com.shakilnwz.wallet.ui.quickadd.QuickAddBottomSheet
import com.shakilnwz.wallet.ui.settings.SettingsScreen
import com.shakilnwz.wallet.ui.sync.SyncScreen
import com.shakilnwz.wallet.ui.sync.SyncViewModel
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object LedgerRoute

@Serializable
data object InsightsRoute

@Serializable
data object SyncRoute

@Serializable
data object SettingsRoute

private data class TopTab(
    val route: Any,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletApp(
    walletViewModel: WalletViewModel,
    syncViewModel: SyncViewModel,
    isLocked: Boolean,
    onUnlockClick: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val context = LocalContext.current

    val userPrefs by walletViewModel.userPrefs.collectAsStateWithLifecycle()
    val selectedMonth by walletViewModel.selectedMonth.collectAsStateWithLifecycle()
    val availableMonths by walletViewModel.availableMonths.collectAsStateWithLifecycle()
    val periodSummary by walletViewModel.periodSummary.collectAsStateWithLifecycle()
    val overallSummary by walletViewModel.overallSummary.collectAsStateWithLifecycle()
    val monthlySummary by walletViewModel.monthlySummary.collectAsStateWithLifecycle()
    val dailyTrend by walletViewModel.dailyTrend.collectAsStateWithLifecycle()
    val monthlyTrend by walletViewModel.monthlyTrend.collectAsStateWithLifecycle()
    val homeTransactions by walletViewModel.homeTransactions.collectAsStateWithLifecycle()
    val ledgerFilter by walletViewModel.ledgerFilter.collectAsStateWithLifecycle()
    val ledgerTransactions by walletViewModel.ledgerTransactions.collectAsStateWithLifecycle()
    val syncStats by walletViewModel.syncStats.collectAsStateWithLifecycle()
    val quickAddDraft by walletViewModel.quickAddDraft.collectAsStateWithLifecycle()

    val serverState by syncViewModel.serverState.collectAsStateWithLifecycle()
    val discoveredPeers by syncViewModel.discoveredPeers.collectAsStateWithLifecycle()
    val peerAddrInput by syncViewModel.peerAddrInput.collectAsStateWithLifecycle()
    val syncing by syncViewModel.syncing.collectAsStateWithLifecycle()
    val syncStatus by syncViewModel.status.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var isListScrolled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        walletViewModel.snackbarEvents.collect { ev ->
            val result = snackbarHostState.showSnackbar(
                message = ev.message,
                actionLabel = ev.actionLabel,
                duration = if (ev.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                ev.onAction?.invoke()
            }
        }
    }

    val isSettings = currentDest?.hasRoute<SettingsRoute>() == true
    val isHomeOrLedger = currentDest?.hasRoute<HomeRoute>() == true ||
        currentDest?.hasRoute<LedgerRoute>() == true

    LaunchedEffect(currentDest) {
        isListScrolled = false
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val topTitle = when {
        currentDest?.hasRoute<LedgerRoute>() == true -> "Ledger"
        currentDest?.hasRoute<InsightsRoute>() == true -> "Insights"
        currentDest?.hasRoute<SyncRoute>() == true -> "P2P Sync"
        currentDest?.hasRoute<SettingsRoute>() == true -> "Settings"
        else -> "Wallet"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        if (isSettings) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    title = {
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        if (!isSettings) {
                            SyncStatusPill(
                                isRunning = serverState.isRunning,
                                port = serverState.port,
                                onClick = { navigateTopLevel(SyncRoute) }
                            )
                            IconButton(onClick = { walletViewModel.toggleMaskBalances() }) {
                                Icon(
                                    imageVector = if (userPrefs.maskBalances) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (userPrefs.maskBalances) "Show balances" else "Hide balances"
                                )
                            }
                            IconButton(onClick = { navController.navigate(SettingsRoute) }) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isSettings) {
                    val tabs = remember {
                        listOf(
                            TopTab(HomeRoute, "Home", Icons.Rounded.Home),
                            TopTab(LedgerRoute, "Ledger", Icons.AutoMirrored.Rounded.ReceiptLong),
                            TopTab(InsightsRoute, "Insights", Icons.Rounded.PieChart),
                            TopTab(SyncRoute, "Sync", Icons.Rounded.Sync)
                        )
                    }
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        tabs.forEach { tab ->
                            val selected = when (tab.route) {
                                HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                                LedgerRoute -> currentDest?.hasRoute<LedgerRoute>() == true
                                InsightsRoute -> currentDest?.hasRoute<InsightsRoute>() == true
                                SyncRoute -> currentDest?.hasRoute<SyncRoute>() == true
                                else -> false
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (isHomeOrLedger) {
                    ExtendedFloatingActionButton(
                        onClick = { walletViewModel.openQuickAdd(QuickAddMode.EXPENSE) },
                        expanded = !isListScrolled,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = "Add Transaction") },
                        text = { Text("Add") }
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable<HomeRoute> {
                    HomeScreen(
                        selectedMonth = selectedMonth,
                        availableMonths = availableMonths,
                        periodSummary = periodSummary,
                        overallSummary = overallSummary,
                        recentTransactions = homeTransactions,
                        maskBalances = userPrefs.maskBalances,
                        excludeTransfers = userPrefs.excludeTransfersFromInsights,
                        onSelectMonth = walletViewModel::selectMonth,
                        onQuickAdd = walletViewModel::openQuickAdd,
                        onSeeAll = { navigateTopLevel(LedgerRoute) },
                        onEditTransaction = walletViewModel::openEdit,
                        onDeleteTransaction = walletViewModel::deleteTransaction,
                        onScrolledStateChanged = { isListScrolled = it }
                    )
                }
                composable<LedgerRoute> {
                    LedgerScreen(
                        selectedMonth = selectedMonth,
                        availableMonths = availableMonths,
                        filter = ledgerFilter,
                        transactions = ledgerTransactions,
                        maskBalances = userPrefs.maskBalances,
                        excludeTransfers = userPrefs.excludeTransfersFromInsights,
                        onSelectMonth = walletViewModel::selectMonth,
                        onSearchChange = walletViewModel::updateLedgerSearch,
                        onTypeChange = walletViewModel::updateLedgerType,
                        onAccountChange = walletViewModel::updateLedgerAccount,
                        onClearCategory = walletViewModel::clearLedgerCategory,
                        onResetFilters = walletViewModel::resetLedgerFilters,
                        onEditTransaction = walletViewModel::openEdit,
                        onDeleteTransaction = walletViewModel::deleteTransaction,
                        onScrolledStateChanged = { isListScrolled = it }
                    )
                }
                composable<InsightsRoute> {
                    InsightsScreen(
                        selectedMonth = selectedMonth,
                        availableMonths = availableMonths,
                        monthlySummary = monthlySummary,
                        overallSummary = overallSummary,
                        dailyTrend = dailyTrend,
                        monthlyTrend = monthlyTrend,
                        maskBalances = userPrefs.maskBalances,
                        onSelectMonth = walletViewModel::selectMonth,
                        onDrillDownCategory = { cat, type ->
                            walletViewModel.drillDownCategory(cat, type)
                            navigateTopLevel(LedgerRoute)
                        }
                    )
                }
                composable<SyncRoute> {
                    SyncScreen(
                        serverState = serverState,
                        discoveredPeers = discoveredPeers,
                        peerAddrInput = peerAddrInput,
                        syncing = syncing,
                        status = syncStatus,
                        onToggleServer = { enabled -> syncViewModel.toggleServer(context, enabled) },
                        onPeerAddrChange = syncViewModel::updatePeerAddr,
                        onSyncNow = syncViewModel::syncWithPeer,
                        onShowMessage = { msg -> walletViewModel.showMessage(msg) }
                    )
                }
                composable<SettingsRoute> {
                    SettingsScreen(
                        userPrefs = userPrefs,
                        syncStats = syncStats,
                        onSetThemeMode = walletViewModel::setThemeMode,
                        onSetDynamicColor = walletViewModel::setDynamicColor,
                        onSetOledDark = walletViewModel::setOledDark,
                        onSetBiometricLock = walletViewModel::setBiometricLock,
                        onSetHideInRecents = walletViewModel::setHideInRecents,
                        onSetExcludeTransfers = walletViewModel::setExcludeTransfersFromInsights,
                        generateCsv = walletViewModel::generateCsv,
                        onImportGioBackup = walletViewModel::importLegacyGioBackup,
                        onClearAllData = walletViewModel::clearAllData,
                        onShowMessage = walletViewModel::showMessage
                    )
                }
            }
        }

        QuickAddBottomSheet(
            draft = quickAddDraft,
            onDismiss = walletViewModel::closeQuickAdd,
            onSwitchMode = walletViewModel::switchQuickAddMode,
            onUpdateDraft = walletViewModel::updateDraft,
            onAddCustomCategory = walletViewModel::addCustomCategory,
            onSwapTransfer = walletViewModel::swapTransferDirection,
            onSave = walletViewModel::saveDraft
        )

        if (isLocked) {
            LockScreenOverlay(onUnlockClick = onUnlockClick)
        }
    }
}

@Composable
private fun SyncStatusPill(
    isRunning: Boolean,
    port: Int,
    onClick: () -> Unit
) {
    val financeColors = WalletThemeExtras.financeColors
    val pulseTransition = rememberInfiniteTransition(label = "sync_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isRunning) financeColors.incomeContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (isRunning) pulseAlpha else 1f)
                    .clip(CircleShape)
                    .background(
                        if (isRunning) financeColors.income else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
            )
            Text(
                text = if (isRunning) ":$port" else "Offline",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (isRunning) financeColors.income else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LockScreenOverlay(
    onUnlockClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Wallet Locked",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Authenticate to view your local balances and transactions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onUnlockClick,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Unlock Wallet")
            }
        }
    }
}
