package com.shakilnwz.wallet.domain

import kotlin.math.abs

/**
 * Handles BDT monetary amounts stored as exact integer paisa (1 ৳ = 100 paisa).
 * Mirrors core/money/money.go and ui/theme/theme.go formatting rules.
 */
object Money {
    /**
     * Parses user keypad input such as "1500", "12.5", ".5", "7.", or "0.05" into paisa.
     * Returns null for blank, negative, signed, malformed, >2 decimal places, or overflowing inputs.
     */
    fun parsePaisa(input: String): Long? {
        val s = input.trim()
        if (s.isEmpty() || s == ".") return null

        val dotIndex = s.indexOf('.')
        val wholeRaw: String
        val fracRaw: String
        if (dotIndex < 0) {
            wholeRaw = s
            fracRaw = ""
        } else {
            wholeRaw = s.substring(0, dotIndex)
            fracRaw = s.substring(dotIndex + 1)
            if (fracRaw.contains('.')) return null
        }

        if (fracRaw.length > 2) return null

        val wholeStr = wholeRaw.ifEmpty { "0" }
        if (!wholeStr.all { it in '0'..'9' }) return null
        if (!fracRaw.all { it in '0'..'9' }) return null

        val whole = wholeStr.toLongOrNull() ?: return null
        val frac = when (fracRaw.length) {
            0 -> 0L
            1 -> fracRaw.toLong() * 10L
            2 -> fracRaw.toLong()
            else -> return null
        }

        if (whole > (Long.MAX_VALUE - frac) / 100L) return null
        return whole * 100L + frac
    }

    /**
     * Renders non-negative paisa back into keypad input text: "1500", "12.50", "0".
     */
    fun toInput(paisa: Long): String {
        val safe = if (paisa < 0) 0L else paisa
        val whole = safe / 100L
        val dec = safe % 100L
        return if (dec == 0L) {
            whole.toString()
        } else {
            "$whole.${dec.toString().padStart(2, '0')}"
        }
    }

    /**
     * Formats a non-negative digit string with Bangladeshi comma grouping
     * (e.g. "100000" -> "1,00,000").
     */
    fun formatBDTInteger(digits: String): String {
        val n = digits.length
        if (n <= 3) return digits
        val last3 = digits.substring(n - 3)
        var rest = digits.substring(0, n - 3)
        val parts = ArrayDeque<String>()
        while (rest.length > 2) {
            parts.addFirst(rest.substring(rest.length - 2))
            rest = rest.substring(0, rest.length - 2)
        }
        if (rest.isNotEmpty()) {
            parts.addFirst(rest)
        }
        return parts.joinToString(",") + "," + last3
    }

    /**
     * Formats an amount in paisa as BDT, e.g. 1234550 -> "৳12,345.50".
     * When [masked] is true, returns "৳ •••••".
     */
    fun formatCurrency(paisa: Long, masked: Boolean = false): String {
        if (masked) return "৳ •••••"
        val sign = if (paisa < 0) "-" else ""
        val magnitude: ULong = if (paisa < 0) 0uL - paisa.toULong() else paisa.toULong()
        val intPart = (magnitude / 100uL).toString()
        val decPart = (magnitude % 100uL).toString().padStart(2, '0')
        return "${sign}৳${formatBDTInteger(intPart)}.$decPart"
    }

    /**
     * Formats raw keypad text such as "125000.5" as "1,25,000.5",
     * preserving trailing decimal dots during active entry.
     */
    fun formatInputGrouping(raw: String): String {
        if (raw.isEmpty()) return "0"
        val dotIndex = raw.indexOf('.')
        return if (dotIndex < 0) {
            formatBDTInteger(raw.ifEmpty { "0" })
        } else {
            val whole = raw.substring(0, dotIndex).ifEmpty { "0" }
            val frac = raw.substring(dotIndex + 1)
            "${formatBDTInteger(whole)}.$frac"
        }
    }

    /**
     * Formats paisa as a plain decimal string ("1250.50", "-1250.50") for CSV export.
     */
    fun formatDecimal(paisa: Long): String {
        val sign = if (paisa < 0) "-" else ""
        val magnitude: ULong = if (paisa < 0) 0uL - paisa.toULong() else paisa.toULong()
        val whole = magnitude / 100uL
        val dec = (magnitude % 100uL).toString().padStart(2, '0')
        return "$sign$whole.$dec"
    }

    /**
     * Applies a keypad digit [0..9] to [currentVal], enforcing max 2 decimal places
     * and Long paisa bounds.
     */
    fun appendDigit(currentVal: String, digit: Int): String? {
        if (digit !in 0..9) return null
        val dotIdx = currentVal.indexOf('.')
        if (dotIdx >= 0 && currentVal.length - dotIdx - 1 >= 2) {
            return null
        }
        val next = if (currentVal == "0") digit.toString() else "$currentVal$digit"
        return if (parsePaisa(next) != null) next else null
    }

    fun appendDot(currentVal: String): String? {
        if (currentVal.contains('.')) return null
        return if (currentVal.isEmpty()) "0." else "$currentVal."
    }

    fun backspace(currentVal: String): String {
        return if (currentVal.isEmpty()) "" else currentVal.dropLast(1)
    }

    fun quickAddTaka(currentVal: String, taka: Long): String? {
        if (taka <= 0) return null
        val cur = parsePaisa(currentVal) ?: 0L
        if (taka > (Long.MAX_VALUE - cur) / 100L) return null
        val next = cur + taka * 100L
        return toInput(abs(next))
    }
}
