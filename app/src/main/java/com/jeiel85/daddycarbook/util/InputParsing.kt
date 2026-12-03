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

    /** 앞뒤 공백과 천 단위 구분 쉼표(예: "50,000")를 걷어낸 숫자 문자열. 숫자 이외 문자가 있으면 null. */
    private fun normalizeDigits(text: String): String? {
        val cleaned = text.trim().replace(",", "").replace(" ", "")
        if (cleaned.isEmpty() || !cleaned.all { it in '0'..'9' }) return null
        return cleaned
    }

    /** 0 이상의 금액(원). 쉼표 허용, 음수·소수·Long 범위 초과는 null. */
    fun parseAmount(text: String): Long? = normalizeDigits(text)?.toLongOrNull()

    /** 0 이상의 주행거리(km). 쉼표 허용, 음수·소수·Int 범위 초과는 null. */
    fun parseMileage(text: String): Int? = normalizeDigits(text)?.toIntOrNull()

    /** 0 이상의 유한한 리터 값. "NaN"·"Infinity"·음수·쉼표가 섞인 값은 null. */
    fun parseLiters(text: String): Double? {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || !cleaned.all { it in '0'..'9' || it == '.' }) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return if (value.isFinite() && value >= 0.0) value else null
    }

    /**
     * 엄격한 YYYY-MM-DD 날짜인지 확인한다. SimpleDateFormat은 기본이 lenient라
     * "2026-13-45"도 받아들이므로 isLenient = false로 검사하고, 자릿수도 고정한다.
     */
    fun isValidIsoDate(text: String): Boolean {
        if (!ISO_DATE_SHAPE.matches(text)) return false
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return try {
            sdf.parse(text) != null
        } catch (e: ParseException) {
            false
        }
    }

    private val ISO_DATE_SHAPE = Regex("""\d{4}-\d{2}-\d{2}""")
}
