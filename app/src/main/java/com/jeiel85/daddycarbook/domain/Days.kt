package com.jeiel85.daddycarbook.domain

import java.util.Calendar
import java.util.TimeZone

/** YYYY-MM-DD 문자열 날짜 계산. minSdk 24에는 java.time이 없어 필요한 만큼만 직접 센다. */
object Days {
    private const val WEEKDAYS = "일월화수목금토"

    // String.format은 기기 언어에 따라 아라비아 숫자가 아닌 숫자를 쓸 수 있다.
    fun format(year: Int, month: Int, day: Int): String =
        year.toString().padStart(4, '0') + "-" + month.toString().padStart(2, '0') + "-" + day.toString().padStart(2, '0')

    fun ofMillis(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
        Calendar.getInstance(zone).run {
            timeInMillis = millis
            format(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))
        }

    fun today(): String = ofMillis(System.currentTimeMillis())

    private fun utc(date: String): Calendar {
        val (y, m, d) = date.split("-").map { it.toInt() }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d) }
    }

    /** 날짜 선택 창(Material)이 쓰는 UTC 자정. */
    fun toUtcMillis(date: String): Long = utc(date).timeInMillis

    fun fromUtcMillis(millis: Long): String = ofMillis(millis, TimeZone.getTimeZone("UTC"))

    fun plus(date: String, days: Int): String = fromUtcMillis(toUtcMillis(date) + days * 86_400_000L)

    /** [from]에서 [to]까지의 날수. 같은 날이면 0. */
    fun between(from: String, to: String): Int = ((toUtcMillis(to) - toUtcMillis(from)) / 86_400_000L).toInt()

    /** 그날 아침 9시(기기 시간대). */
    fun morning(date: String, zone: TimeZone = TimeZone.getDefault()): Long {
        val (y, m, d) = date.split("-").map { it.toInt() }
        return Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, 9, 0, 0) }.timeInMillis
    }

    fun weekday(date: String): Char = WEEKDAYS[utc(date).get(Calendar.DAY_OF_WEEK) - 1]

    /** [months]달 뒤 같은 날. 그달에 그날이 없으면 말일. */
    fun plusMonths(date: String, months: Int): String {
        val (y, m, d) = date.split("-").map { it.toInt() }
        val index = y * 12 + (m - 1) + months
        val year = index.floorDiv(12)
        val month = index.mod(12) + 1
        return format(year, month, minOf(d, DateInput.daysInMonth(year, month)))
    }

    /** 두 날 사이의 달수. 보름이 넘으면 올린다. */
    fun monthsBetween(from: String, to: String): Int {
        val (y1, m1, _) = from.split("-").map { it.toInt() }
        val (y2, m2, _) = to.split("-").map { it.toInt() }
        val near = (y2 - y1) * 12 + (m2 - m1)
        return listOf(near - 1, near, near + 1).minBy { kotlin.math.abs(between(plusMonths(from, it), to)) }
    }

    /** "3월 중순". 짐작한 날을 하루까지 정확한 것처럼 보이지 않게 한다. */
    fun rough(date: String, today: String): String {
        val (y, m, d) = date.split("-").map { it.toInt() }
        val part = if (d <= 10) "초" else if (d <= 20) "중순" else "말"
        return (if (y == today.take(4).toInt()) "" else "${y}년 ") + "${m}월 $part"
    }

    fun long(date: String): String {
        if (!DateInput.isValid(date)) return "날짜 모름"
        val (y, m, d) = date.split("-").map { it.toInt() }
        return "${y}년 ${m}월 ${d}일 ${weekday(date)}요일"
    }

    fun monthDay(date: String): String {
        val (_, m, d) = date.split("-").map { it.toInt() }
        return "${m}월 ${d}일"
    }

    /** "2024.3.15". 날짜를 모르면 "날짜 모름". */
    fun dotted(date: String): String {
        if (!DateInput.isValid(date)) return "날짜 모름"
        val (y, m, d) = date.split("-").map { it.toInt() }
        return "$y.$m.$d"
    }
}
