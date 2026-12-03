package com.jeiel85.daddycarbook.util

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 입력 폼의 숫자·날짜 문자열을 저장 가능한 값으로 바꾸는 순수 함수 모음.
 *
 * 모두 "해석할 수 없으면 null"을 돌려준다. 호출하는 화면은 null이면 저장을 막고 오류 문구를 보여 줘야 한다.
 * (예전처럼 `toIntOrNull() ?: 0`으로 대체하면 오타 하나로 주행거리·금액이 0으로 덮어써진다.)
 */
object InputParsing {

    /**
     * 아랍-인도 숫자(٠-٩)·페르시아 숫자(۰-۹) 등 유니코드 십진 숫자를 ASCII 0-9로 바꾼다.
     * ar-EG·fa-IR 로캘 키보드나 예전 버전이 기기 로캘로 만들어 저장한 날짜도 같은 값으로 읽기 위해 쓴다.
     */
    fun toAsciiDigits(text: String): String {
        if (text.all { it.code < 128 }) return text
        val sb = StringBuilder(text.length)
        for (c in text) {
            val d = if (c.code >= 128) Character.digit(c, 10) else -1
            sb.append(if (d >= 0) '0' + d else c)
        }
        return sb.toString()
    }

    /**
     * 앞뒤 공백을 걷어낸 ASCII 숫자 문자열. 쉼표는 천 단위 묶음("50,000", "1,234,567")일 때만 허용하고,
     * "50,00"·",500"·"5,0000"처럼 위치가 틀린 쉼표는 거부한다(그냥 지우면 "50,00"이 5000이 된다).
     */
    private fun normalizeDigits(text: String): String? {
        val cleaned = toAsciiDigits(text.trim())
        return when {
            PLAIN_DIGITS.matches(cleaned) -> cleaned
            GROUPED_DIGITS.matches(cleaned) -> cleaned.replace(",", "")
            else -> null
        }
    }

    /** 0 이상의 금액(원). 쉼표 허용, 음수·소수·Long 범위 초과는 null. */
    fun parseAmount(text: String): Long? = normalizeDigits(text)?.toLongOrNull()

    /** 0 이상의 주행거리(km). 쉼표 허용, 음수·소수·Int 범위 초과는 null. */
    fun parseMileage(text: String): Int? = normalizeDigits(text)?.toIntOrNull()

    /** 0 이상의 유한한 리터 값. "NaN"·"Infinity"·음수·쉼표가 섞인 값은 null. */
    fun parseLiters(text: String): Double? {
        val cleaned = toAsciiDigits(text.trim())
        if (cleaned.isEmpty() || !cleaned.all { it in '0'..'9' || it == '.' }) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return if (value.isFinite() && value >= 0.0) value else null
    }

    /**
     * 엄격한 YYYY-MM-DD 날짜면 ASCII 숫자로 정규화한 문자열을, 아니면 null을 돌려준다.
     * 현지 숫자(예: "٢٠٢٦-١٢-٠٣")는 ASCII로 바꾼 뒤 검사한다. SimpleDateFormat은 기본이 lenient라
     * "2026-13-45"도 받아들이므로 isLenient = false로 검사하고, 자릿수도 고정한다.
     */
    fun normalizeIsoDate(text: String): String? {
        val ascii = toAsciiDigits(text.trim())
        if (!ISO_DATE_SHAPE.matches(ascii)) return null
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return try {
            if (sdf.parse(ascii) != null) ascii else null
        } catch (e: ParseException) {
            null
        }
    }

    fun isValidIsoDate(text: String): Boolean = normalizeIsoDate(text) != null

    private val ISO_DATE_SHAPE = Regex("""[0-9]{4}-[0-9]{2}-[0-9]{2}""")
    private val PLAIN_DIGITS = Regex("""[0-9]+""")
    private val GROUPED_DIGITS = Regex("""[0-9]{1,3}(,[0-9]{3})+""")
}
