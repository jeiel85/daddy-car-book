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
        assertEquals(500L, InputParsing.parseAmount("500"))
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

    @Test
    fun parseAmount_rejectsMisplacedThousandsSeparators() {
        // 쉼표를 그냥 지우면 "50,00"이 5000으로 저장된다(PR #2 리뷰 지적 회귀 테스트).
        assertNull(InputParsing.parseAmount("50,00"))
        assertNull(InputParsing.parseAmount("5,0000"))
        assertNull(InputParsing.parseAmount(",500"))
        assertNull(InputParsing.parseAmount("500,"))
        assertNull(InputParsing.parseAmount("1,,000"))
        assertNull(InputParsing.parseAmount("1234,567"))
        assertNull(InputParsing.parseMileage("42,00"))
    }

    @Test
    fun parsing_acceptsLocaleDigits() {
        // ar-EG(아랍-인도 숫자)·fa-IR(페르시아 숫자) 키보드 입력
        assertEquals(50_000L, InputParsing.parseAmount("٥٠,٠٠٠"))
        assertEquals(42_000, InputParsing.parseMileage("۴۲۰۰۰"))
        assertEquals(32.5, InputParsing.parseLiters("٣٢.٥")!!, 0.0)
    }

    @Test
    fun normalizeIsoDate_convertsLocaleDigitsAndRejectsInvalid() {
        assertEquals("2026-12-03", InputParsing.normalizeIsoDate("2026-12-03"))
        // 예전 버전이 ar-EG·fa-IR 로캘 SimpleDateFormat/String.format으로 만든 날짜
        assertEquals("2026-12-03", InputParsing.normalizeIsoDate("٢٠٢٦-١٢-٠٣"))
        assertEquals("2027-06-01", InputParsing.normalizeIsoDate("۲۰۲۷-۰۶-۰۱"))
        assertNull(InputParsing.normalizeIsoDate("٢٠٢٦-١٣-٠٣"))
        assertNull(InputParsing.normalizeIsoDate(""))
    }

    @Test
    fun toAsciiDigits_leavesOtherCharactersAlone() {
        assertEquals("2026-12", InputParsing.toAsciiDigits("٢٠٢٦-١٢"))
        assertEquals("엔진오일 2026", InputParsing.toAsciiDigits("엔진오일 2026"))
    }
}
