package com.shakilnwz.wallet.sync

import com.shakilnwz.wallet.data.WalletRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class SyncServerState(
    val isRunning: Boolean = false,
    val port: Int = 0,
    val localIp: String? = null,
    val error: String? = null
)

class SyncServerController(
    private val repository: WalletRepository,
    private val nsdDiscovery: NsdSyncDiscovery
) {
    private val _state = MutableStateFlow(SyncServerState(localIp = LocalNetwork.getLocalIpv4Address()))
    val state: StateFlow<SyncServerState> = _state.asStateFlow()

    private val _onRemoteMerged = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val onRemoteMerged: SharedFlow<Unit> = _onRemoteMerged.asSharedFlow()

    private val server = KtorSyncServer(repository) {
        _onRemoteMerged.tryEmit(Unit)
    }

    suspend fun start(): SyncServerState {
        val devId = repository.getDeviceId()
        return runCatching {
            val port = server.start(KtorSyncServer.DEFAULT_PORT)
            val ip = LocalNetwork.getLocalIpv4Address()
            nsdDiscovery.registerService(port, devId)
            SyncServerState(
                isRunning = true,
                port = port,
                localIp = ip,
                error = null
            )
        }.getOrElse { err ->
            SyncServerState(
                isRunning = false,
                port = 0,
                localIp = LocalNetwork.getLocalIpv4Address(),
                error = err.message ?: "Failed to start sync server"
            )
        }.also { _state.value = it }
    }

    suspend fun stop() {
        nsdDiscovery.unregisterService()
        server.stop()
        _state.value = SyncServerState(
            isRunning = false,
            port = 0,
            localIp = LocalNetwork.getLocalIpv4Address(),
            error = null
        )
    }

    fun refreshLocalIp() {
        _state.value = _state.value.copy(localIp = LocalNetwork.getLocalIpv4Address())
    }
}
