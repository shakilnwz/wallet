package com.shakilnwz.wallet.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

data class DiscoveredPeer(
    val serviceName: String,
    val host: String,
    val port: Int
) {
    val address: String get() = "$host:$port"
}

class NsdSyncDiscovery(context: Context) {
    private val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var registeredServiceName: String? = null

    fun registerService(port: Int, deviceId: String) {
        unregisterService()
        val shortName = "$SERVICE_PREFIX${deviceId.take(6)}"
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = shortName
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                registeredServiceName = info.serviceName
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                registrationListener = null
            }

            override fun onServiceUnregistered(arg0: NsdServiceInfo) {
                registeredServiceName = null
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun unregisterService() {
        val listener = registrationListener ?: return
        registrationListener = null
        registeredServiceName = null
        runCatching { nsdManager.unregisterService(listener) }
    }

    fun discoverPeers(localDeviceId: String): Flow<List<DiscoveredPeer>> = callbackFlow {
        val peers = LinkedHashMap<String, DiscoveredPeer>()
        val selfPrefix = "$SERVICE_PREFIX${localDeviceId.take(6)}"
        val resolveMutex = Mutex()
        val executor = Executors.newSingleThreadExecutor()
        val activeCallbacks = mutableListOf<Any>()

        fun emitSnapshot() {
            trySend(peers.values.toList())
        }

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("wallet-sync")) return
                val svcName = serviceInfo.serviceName ?: return
                if (svcName == registeredServiceName || svcName.equals(selfPrefix, ignoreCase = true)) {
                    return
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val cb = object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                        override fun onServiceUpdated(info: NsdServiceInfo) {
                            val host = info.hostAddresses
                                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                                ?.hostAddress
                                ?: info.hostAddresses.firstOrNull()?.hostAddress
                                ?: return
                            if (info.port > 0) {
                                peers[info.serviceName] = DiscoveredPeer(info.serviceName, host, info.port)
                                emitSnapshot()
                            }
                        }

                        override fun onServiceLost() {
                            peers.remove(svcName)
                            emitSnapshot()
                        }

                        override fun onServiceInfoCallbackUnregistered() = Unit
                    }
                    activeCallbacks += cb
                    runCatching { nsdManager.registerServiceInfoCallback(serviceInfo, executor, cb) }
                } else {
                    launch {
                        resolveMutex.withLock {
                            val resolved = resolveLegacy(serviceInfo)
                            if (resolved != null) {
                                peers[resolved.serviceName] = resolved
                                emitSnapshot()
                            }
                        }
                    }
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val svcName = serviceInfo.serviceName ?: return
                if (peers.remove(svcName) != null) {
                    emitSnapshot()
                }
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }
        }

        runCatching {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        }

        awaitClose {
            runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activeCallbacks.filterIsInstance<NsdManager.ServiceInfoCallback>().forEach { cb ->
                    runCatching { nsdManager.unregisterServiceInfoCallback(cb) }
                }
            }
            executor.shutdownNow()
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveLegacy(serviceInfo: NsdServiceInfo): DiscoveredPeer? =
        suspendCoroutine { cont ->
            var resumed = false
            nsdManager.resolveService(
                serviceInfo,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        if (!resumed) {
                            resumed = true
                            cont.resume(null)
                        }
                    }

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        if (!resumed) {
                            resumed = true
                            val host = info.host?.hostAddress
                            if (!host.isNullOrBlank() && info.port > 0) {
                                cont.resume(DiscoveredPeer(info.serviceName, host, info.port))
                            } else {
                                cont.resume(null)
                            }
                        }
                    }
                }
            )
        }

    companion object {
        const val SERVICE_TYPE = "_wallet-sync._tcp."
        private const val SERVICE_PREFIX = "Wallet-"
    }
}
