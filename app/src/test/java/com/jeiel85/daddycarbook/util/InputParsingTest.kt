package com.jeiel85.daddycarbook.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputParsingTest {

    @Test
    fun parseAmount_acceptsThousandsSeparatorsAndWhitespace() {
        assertEquals(50_000L, InputParsing.parseAmount("50,000"))
        assertEquals(1_234_567L, InputParsing.parseAmount(" 1,234,567 "))
        assertEquals(0L, InputParsing.parseAmount("0"))
    }

    @Test
    fun parseAmount_rejectsBlankNegativeDecimalAndOverflow() {
        assertNull(InputParsing.parseAmount(""))
        assertNull(InputParsing.parseAmount("   "))
        assertNull(InputParsing.parseAmount("-5000"))
        assertNull(InputParsing.parseAmount("50000.5"))
        assertNull(InputParsing.parseAmount("오만원"))
        assertNull(InputParsing.parseAmount("99999999999999999999"))
    }

    @Test
    fun parseMileage_rejectsValuesBeyondIntRange() {
        assertEquals(42_000, InputParsing.parseMileage("42,000"))
        assertEquals(Int.MAX_VALUE, InputParsing.parseMileage(Int.MAX_VALUE.toString()))
        assertNull(InputParsing.parseMileage("2147483648"))
        assertNull(InputParsing.parseMileage("12a"))
        assertNull(InputParsing.parseMileage(""))
    }

    @Test
    fun parseLiters_rejectsNonFiniteNegativeAndCommaDecimal() {
        assertEquals(32.5, InputParsing.parseLiters("32.5")!!, 0.0)
        assertEquals(40.0, InputParsing.parseLiters(" 40 ")!!, 0.0)
        assertNull(InputParsing.parseLiters("NaN"))
        assertNull(InputParsing.parseLiters("Infinity"))
        assertNull(InputParsing.parseLiters("-3"))
        assertNull(InputParsing.parseLiters("32,5"))
        assertNull(InputParsing.parseLiters("1.2.3"))
        assertNull(InputParsing.parseLiters(""))
    }

    @Test
    fun isValidIsoDate_isStrict() {
        assertTrue(InputParsing.isValidIsoDate("2026-12-03"))
        assertTrue(InputParsing.isValidIsoDate("2028-02-29"))
        assertFalse(InputParsing.isValidIsoDate("2027-02-29"))
        assertFalse(InputParsing.isValidIsoDate("2026-13-01"))
        assertFalse(InputParsing.isValidIsoDate("2026-12-45"))
        assertFalse(InputParsing.isValidIsoDate("2026/12/03"))
        assertFalse(InputParsing.isValidIsoDate("2026-1-3"))
        assertFalse(InputParsing.isValidIsoDate(""))
    }
}
