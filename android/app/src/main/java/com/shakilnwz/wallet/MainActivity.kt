package com.shakilnwz.wallet

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shakilnwz.wallet.data.prefs.UserPrefs
import com.shakilnwz.wallet.security.BiometricLockManager
import com.shakilnwz.wallet.ui.QuickAddMode
import com.shakilnwz.wallet.ui.WalletApp
import com.shakilnwz.wallet.ui.WalletViewModel
import com.shakilnwz.wallet.ui.sync.SyncViewModel
import com.shakilnwz.wallet.ui.theme.WalletTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Extends FragmentActivity for AndroidX BiometricPrompt compatibility.
 */
class MainActivity : FragmentActivity() {
    private val container: AppContainer
        get() = (application as WalletApplication).container

    private val walletViewModel: WalletViewModel by viewModels { container.walletViewModelFactory }
    private val syncViewModel: SyncViewModel by viewModels { container.syncViewModelFactory }

    private var isLocked by mutableStateOf(false)
    private var backgroundedAtMs: Long = 0L
    private var pendingDeepLinkMode: QuickAddMode? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialPrefs = runBlocking { container.prefsStore.prefs.first() }
        if (initialPrefs.biometricLock) {
            isLocked = true
        }
        if (initialPrefs.hideInRecents) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        handleDeepLinkIntent(intent)

        setContent {
            val prefs by walletViewModel.userPrefs.collectAsStateWithLifecycle(initialValue = initialPrefs)

            LaunchedEffect(prefs.hideInRecents) {
                if (prefs.hideInRecents) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(Unit) {
                container.syncServerController.onRemoteMerged.collect {
                    walletViewModel.notifyExternalSyncMutation()
                }
            }

            LaunchedEffect(isLocked) {
                if (!isLocked) {
                    pendingDeepLinkMode?.let { mode ->
                        pendingDeepLinkMode = null
                        walletViewModel.openQuickAdd(mode)
                    }
                }
            }

            WalletTheme(userPrefs = prefs) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WalletApp(
                        walletViewModel = walletViewModel,
                        syncViewModel = syncViewModel,
                        isLocked = isLocked,
                        onUnlockClick = { triggerUnlock() }
                    )
                }
            }
        }

        if (isLocked) {
            triggerUnlock()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            backgroundedAtMs = SystemClock.elapsedRealtime()
        }
    }

    override fun onStart() {
        super.onStart()
        val prefs: UserPrefs = walletViewModel.userPrefs.value
        if (prefs.biometricLock && !isLocked && backgroundedAtMs > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - backgroundedAtMs
            if (elapsed > LOCK_TIMEOUT_MS) {
                isLocked = true
                triggerUnlock()
            }
        }
        backgroundedAtMs = 0L
    }

    private fun triggerUnlock() {
        BiometricLockManager.authenticate(
            activity = this,
            onSuccess = {
                isLocked = false
                pendingDeepLinkMode?.let { mode ->
                    pendingDeepLinkMode = null
                    walletViewModel.openQuickAdd(mode)
                }
            },
            onError = { msg ->
                walletViewModel.showMessage(msg, isError = true)
            }
        )
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "wallet" && data.host == "quick-add") {
            val mode = when (data.getQueryParameter("mode")?.lowercase()) {
                "income" -> QuickAddMode.INCOME
                "transfer" -> QuickAddMode.TRANSFER
                else -> QuickAddMode.EXPENSE
            }
            if (isLocked) {
                pendingDeepLinkMode = mode
            } else {
                walletViewModel.openQuickAdd(mode)
            }
        }
    }

    private companion object {
        const val LOCK_TIMEOUT_MS = 30_000L
    }
}
