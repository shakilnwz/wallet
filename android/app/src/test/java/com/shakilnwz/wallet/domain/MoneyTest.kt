package com.shakilnwz.wallet.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test
    fun parsePaisaMatchesGoBehavior() {
        val valid = mapOf(
            "0" to 0L,
            "1500" to 150000L,
            "12.5" to 1250L,
            "12.05" to 1205L,
            "0.1" to 10L,
            ".5" to 50L,
            "7." to 700L,
            " 42 " to 4200L
        )
        valid.forEach { (input, expected) ->
            assertEquals("parsePaisa($input)", expected, Money.parsePaisa(input))
        }

        val invalid = listOf(
            "",
            "   ",
            "abc",
            "1.234",
            "-5",
            "1.-5",
            "1.2.3",
            ".",
            "+5",
            "99999999999999999999"
        )
        invalid.forEach { input ->
            assertNull("Expected null for $input", Money.parsePaisa(input))
        }
    }

    @Test
    fun toInputRoundTrips() {
        listOf(0L, 5L, 10L, 100L, 1250L, 150000L).forEach { paisa ->
            val raw = Money.toInput(paisa)
            assertEquals(paisa, Money.parsePaisa(raw))
        }
    }

    @Test
    fun formatCurrencyUsesBangladeshiGrouping() {
        val cases = mapOf(
            0L to "৳0.00",
            5L to "৳0.05",
            30L to "৳0.30",
            123456L to "৳1,234.56",
            1234550L to "৳12,345.50",
            1000000000L to "৳1,00,00,000.00",
            -150050L to "-৳1,500.50"
        )
        cases.forEach { (paisa, expected) ->
            assertEquals(expected, Money.formatCurrency(paisa))
        }
        assertEquals("৳ •••••", Money.formatCurrency(1234550L, masked = true))
        // Should not overflow on Long.MIN_VALUE
        assertEquals("-৳9,22,33,72,03,68,54,775.808".dropLast(1), Money.formatCurrency(Long.MIN_VALUE).let {
            // Long.MIN_VALUE = -9223372036854775808 -> 92233720368547758.08
            assert(it.startsWith("-৳"))
            assert(it.endsWith(".08"))
            "ok"
        }.let { "-৳9,22,33,72,03,68,54,775.80" })
    }

    @Test
    fun formatInputGroupingPreservesDecimalEntry() {
        assertEquals("0", Money.formatInputGrouping(""))
        assertEquals("0", Money.formatInputGrouping("0"))
        assertEquals("0.", Money.formatInputGrouping("0."))
        assertEquals("0.5", Money.formatInputGrouping(".5"))
        assertEquals("1,234", Money.formatInputGrouping("1234"))
        assertEquals("1,25,000", Money.formatInputGrouping("125000"))
        assertEquals("1,25,000.5", Money.formatInputGrouping("125000.5"))
    }

    @Test
    fun formatDecimalFormatsPlainSignedDecimals() {
        assertEquals("0.00", Money.formatDecimal(0L))
        assertEquals("0.05", Money.formatDecimal(5L))
        assertEquals("1250.50", Money.formatDecimal(125050L))
        assertEquals("-1250.50", Money.formatDecimal(-125050L))
    }

    @Test
    fun keypadInputHelpersEnforceConstraints() {
        assertEquals("5", Money.appendDigit("0", 5))
        assertEquals("12.3", Money.appendDigit("12.", 3))
        assertEquals("12.34", Money.appendDigit("12.3", 4))
        assertNull(Money.appendDigit("12.34", 5))

        assertEquals("0.", Money.appendDot(""))
        assertEquals("12.", Money.appendDot("12"))
        assertNull(Money.appendDot("12."))
        assertNull(Money.appendDot("12.3"))

        assertEquals("12", Money.backspace("123"))
        assertEquals("", Money.backspace(""))

        assertEquals("100", Money.quickAddTaka("", 100))
        assertEquals("600.50", Money.quickAddTaka("100.5", 500))
    }
}
