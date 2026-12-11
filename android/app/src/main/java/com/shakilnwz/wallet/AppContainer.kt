package com.shakilnwz.wallet

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shakilnwz.wallet.data.WalletRepository
import com.shakilnwz.wallet.data.db.WalletDatabase
import com.shakilnwz.wallet.data.migration.GioLegacyMigrator
import com.shakilnwz.wallet.data.prefs.UserPrefsStore
import com.shakilnwz.wallet.sync.KtorSyncClient
import com.shakilnwz.wallet.sync.NsdSyncDiscovery
import com.shakilnwz.wallet.sync.SyncServerController
import com.shakilnwz.wallet.ui.WalletViewModel
import com.shakilnwz.wallet.ui.sync.SyncViewModel
import com.shakilnwz.wallet.widget.WalletWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: WalletDatabase by lazy { WalletDatabase.create(appContext) }
    val prefsStore: UserPrefsStore by lazy { UserPrefsStore(appContext) }
    val migrator: GioLegacyMigrator by lazy { GioLegacyMigrator(appContext, database) }
    val repository: WalletRepository by lazy { WalletRepository(database, migrator) }

    val nsdDiscovery: NsdSyncDiscovery by lazy { NsdSyncDiscovery(appContext) }
    val syncServerController: SyncServerController by lazy {
        SyncServerController(repository, nsdDiscovery)
    }
    val syncClient: KtorSyncClient by lazy { KtorSyncClient() }

    fun refreshWidgetsAsync() {
        applicationScope.launch {
            WalletWidgetUpdater.refresh(appContext)
        }
    }

    val walletViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            WalletViewModel(
                repository = repository,
                prefsStore = prefsStore,
                migrator = migrator,
                onDataMutated = ::refreshWidgetsAsync
            )
        }
    }

    val syncViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            SyncViewModel(
                repository = repository,
                serverController = syncServerController,
                syncClient = syncClient,
                nsdDiscovery = nsdDiscovery,
                onDataMutated = ::refreshWidgetsAsync
            )
        }
    }

    init {
        applicationScope.launch {
            repository.ensureInitialized()
            refreshWidgetsAsync()
        }
        applicationScope.launch {
            syncServerController.onRemoteMerged.collect {
                refreshWidgetsAsync()
            }
        }
    }
}
