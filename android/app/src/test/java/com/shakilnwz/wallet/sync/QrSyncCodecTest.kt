package com.shakilnwz.wallet.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrSyncCodecTest {
    @Test
    fun encodesAndParsesSyncPayloads() {
        val encoded = QrSyncCodec.encodePayload("192.168.1.42", 8080)
        assertEquals("wallet-sync://v2/192.168.1.42:8080", encoded)
        assertEquals("192.168.1.42:8080", QrSyncCodec.parsePayload(encoded))
        assertEquals("192.168.1.42:8080", QrSyncCodec.parsePayload("  wallet-sync://v2/192.168.1.42:8080/  "))
        assertEquals("192.168.1.42:8080", QrSyncCodec.parsePayload("http://192.168.1.42:8080/"))
        assertEquals("10.0.0.5:9090", QrSyncCodec.parsePayload("10.0.0.5:9090"))
        assertEquals("wallet.local", QrSyncCodec.parsePayload("http://wallet.local"))
    }

    @Test
    fun rejectsInvalidPayloads() {
        assertNull(QrSyncCodec.parsePayload(""))
        assertNull(QrSyncCodec.parsePayload("   "))
        assertNull(QrSyncCodec.parsePayload("wallet-sync://v2/"))
        assertNull(QrSyncCodec.parsePayload("wallet-sync://v2/192.168.1.1:99999"))
        assertNull(QrSyncCodec.parsePayload("192.168.1.1:abc"))
        assertNull(QrSyncCodec.parsePayload("hello world"))
        assertNull(QrSyncCodec.parsePayload("192.168.1.1:8080/extra"))
    }
}
