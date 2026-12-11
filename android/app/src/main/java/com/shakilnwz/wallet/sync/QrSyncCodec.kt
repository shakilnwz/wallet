package com.shakilnwz.wallet.sync

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URI

object QrSyncCodec {
    private const val PREFIX = "wallet-sync://v2/"

    fun encodePayload(ip: String, port: Int): String = "$PREFIX$ip:$port"

    /**
     * Parses `wallet-sync://v2/<host>:<port>`, `http(s)://<host>:<port>`, or bare `<host>:<port>`.
     * Returns normalized `<host>:<port>` (or `<host>` when URL omits port), or null if invalid.
     */
    fun parsePayload(raw: String): String? {
        val s = raw.trim()
        if (s.isEmpty() || s.any { it.isWhitespace() }) return null

        if (s.startsWith(PREFIX, ignoreCase = true)) {
            val remainder = s.substring(PREFIX.length).trimEnd('/')
            return validateHostPort(remainder)
        }

        if (s.startsWith("http://", ignoreCase = true) || s.startsWith("https://", ignoreCase = true)) {
            val uri = runCatching { URI(s) }.getOrNull() ?: return null
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            return if (uri.port in 1..65535) "$host:${uri.port}" else host
        }

        return validateHostPort(s.trimEnd('/'))
    }

    private fun validateHostPort(value: String): String? {
        if (value.isEmpty() || value.contains('/')) return null
        val colonIdx = value.lastIndexOf(':')
        if (colonIdx <= 0 || colonIdx == value.lastIndex) return null
        val host = value.substring(0, colonIdx)
        val portStr = value.substring(colonIdx + 1)
        val port = portStr.toIntOrNull() ?: return null
        if (host.isBlank() || port !in 1..65535) return null
        return "$host:$port"
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val rowOffset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }
}
