package com.shakilnwz.wallet.sync

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

object LocalNetwork {
    /**
     * Returns the device's active LAN IPv4 address without sending packets,
     * mirroring sync/server.go's LocalIP() with a NetworkInterface fallback.
     */
    fun getLocalIpv4Address(): String? {
        runCatching {
            DatagramSocket().use { socket ->
                socket.connect(InetAddress.getByName("192.0.2.1"), 9)
                val local = socket.localAddress
                if (local is Inet4Address && !local.isLoopbackAddress && !local.isLinkLocalAddress) {
                    return local.hostAddress
                }
            }
        }

        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        return@runCatching addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }
}
