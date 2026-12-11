package com.shakilnwz.wallet.ui.sync

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shakilnwz.wallet.data.WalletRepository
import com.shakilnwz.wallet.sync.DiscoveredPeer
import com.shakilnwz.wallet.sync.KtorSyncClient
import com.shakilnwz.wallet.sync.NsdSyncDiscovery
import com.shakilnwz.wallet.sync.SyncForegroundService
import com.shakilnwz.wallet.sync.SyncServerController
import com.shakilnwz.wallet.sync.SyncServerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SyncStatusUi(
    val message: String,
    val isError: Boolean
)

class SyncViewModel(
    private val repository: WalletRepository,
    private val serverController: SyncServerController,
    private val syncClient: KtorSyncClient,
    private val nsdDiscovery: NsdSyncDiscovery,
    private val onDataMutated: () -> Unit = {}
) : ViewModel() {

    val serverState: StateFlow<SyncServerState> = serverController.state

    private val _peerAddrInput = MutableStateFlow("")
    val peerAddrInput: StateFlow<String> = _peerAddrInput.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _status = MutableStateFlow<SyncStatusUi?>(null)
    val status: StateFlow<SyncStatusUi?> = _status.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val discoveredPeers: StateFlow<List<DiscoveredPeer>> =
        flow { emit(repository.getDeviceId()) }
            .flatMapLatest { devId -> nsdDiscovery.discoverPeers(devId) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    init {
        viewModelScope.launch {
            val saved = repository.getMeta(WalletRepository.META_LAST_PEER)
            if (!saved.isNullOrBlank()) {
                _peerAddrInput.value = saved
            }
            serverController.refreshLocalIp()
        }
    }

    fun updatePeerAddr(value: String) {
        _peerAddrInput.value = value
    }

    fun toggleServer(context: Context, enabled: Boolean) {
        if (enabled) {
            SyncForegroundService.start(context)
        } else {
            SyncForegroundService.stop(context)
        }
    }

    fun syncWithPeer(rawAddr: String = _peerAddrInput.value) {
        val trimmed = rawAddr.trim()
        if (trimmed.isEmpty()) {
            _status.value = SyncStatusUi("Enter or scan the other device's address first.", isError = true)
            return
        }
        if (_syncing.value) return

        _peerAddrInput.value = trimmed
        _syncing.value = true
        _status.value = SyncStatusUi("Syncing with $trimmed...", isError = false)

        viewModelScope.launch {
            runCatching {
                repository.setMeta(WalletRepository.META_LAST_PEER, trimmed)
                syncClient.fullTwoWaySync(trimmed, repository)
            }.onSuccess { res ->
                if (res.pulledInserted + res.pulledUpdated > 0) {
                    onDataMutated()
                }
                _status.value = SyncStatusUi(
                    "Synced. Received ${res.pulledInserted} new, ${res.pulledUpdated} updated · Sent ${res.pushedInserted} new, ${res.pushedUpdated} updated.",
                    isError = false
                )
            }.onFailure { err ->
                _status.value = SyncStatusUi(
                    "Sync failed: ${err.message ?: "Unknown error"}",
                    isError = true
                )
            }
            _syncing.value = false
        }
    }
}
