package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Fuel
import kotlin.math.ceil

enum class Level { OVERDUE, SOON, OK, UNKNOWN }

data class CareStatus(
    val care: Care,
    /** 마지막으로 바꾼 기록. */
    val last: Entry?,
    val dueDate: String?,
    val dueKm: Int?,
    val leftDays: Int?,
    val leftKm: Int?,
    /** 날짜와 거리 중 먼저 올 것으로 보이는 날. 거리는 이 차가 달려 온 속도로 짐작한다. */
    val expected: String?,
    /** [expected]가 정한 날이 아니라 거리로 짐작한 날인지. */
    val guessed: Boolean,
    val level: Level,
    /** 교체 주기를 얼마나 썼는지 0~1. */
    val used: Float,
)

/** 자주 챙기는 항목과 처음 넣어 주는 주기. */
class CareTemplate(val name: String, val everyKm: Int?, val everyMonths: Int?, val note: String = "", val starter: Boolean = false, val fuels: Set<Fuel> = Fuel.entries.toSet())

object Cares {
    const val INSURANCE = "자동차보험 만기"
    const val INSPECTION = "자동차 정기검사"
    private val ENGINE = setOf(Fuel.GASOLINE, Fuel.DIESEL, Fuel.LPG)

    /** 2025~2027년형 현대·기아 승용차 취급설명서의 통상 조건 점검표에서 흔한 값. 차마다 다르므로 화면에서 늘 고칠 수 있게 한다. */
    val TEMPLATES = listOf(
        CareTemplate("엔진오일", 10_000, 12, "짧은 거리나 막히는 길이 잦으면 절반으로 줄이세요", true, ENGINE),
        CareTemplate("에어컨 필터", 15_000, 12, "", true),
        CareTemplate("타이어 위치 교환", 10_000, 12, "", true),
        CareTemplate("와이퍼", null, 12, "줄이 남거나 떨리면 먼저 바꾸세요", true),
        CareTemplate("브레이크액", 50_000, null, "", true),
        CareTemplate("엔진 에어필터", 40_000, null, "먼지 많은 길을 다니면 더 자주", false, ENGINE),
        CareTemplate("냉각수", 40_000, 24, "새 차의 첫 교체는 20만km·10년으로 긴 차가 많아요"),
        CareTemplate("점화플러그", 75_000, null, "차에 따라 15만km까지 쓰기도 해요", false, setOf(Fuel.GASOLINE, Fuel.LPG)),
        CareTemplate("브레이크 패드", 40_000, null, "닳은 정도를 보고 바꾸는 부품이에요"),
        CareTemplate("배터리", null, 48, "시동이 무거워지면 먼저 점검하세요"),
        CareTemplate("타이어", 50_000, 60, "홈 깊이 1.6mm가 법으로 정한 한계예요"),
        CareTemplate("변속기 오일", 100_000, null, "평소에는 바꾸지 않아도 되는 차가 많아요"),
        CareTemplate("요소수", 10_000, null, "", false, setOf(Fuel.DIESEL)),
    )

    fun starters(fuel: Fuel): List<Care> = TEMPLATES.filter { it.starter && fuel in it.fuels }.map { Care(carId = 0, name = it.name, everyKm = it.everyKm, everyMonths = it.everyMonths) }

    /** 정비 기록에서 고를 이름. 챙길 일에 있는 것을 앞에 둔다. */
    fun serviceNames(cares: List<Care>, fuel: Fuel): List<String> =
        (cares.filterNot { it.fixed }.map { it.name } + TEMPLATES.filter { fuel in it.fuels }.map { it.name }).distinct()

    fun status(care: Care, entries: List<Entry>, today: String): CareStatus {
        val last = entries.filter { it.kind == EntryKind.SERVICE && care.name in it.itemList }.maxWithOrNull(FuelMath.ORDER)
        val dueDate = if (care.fixed) care.dueDate.ifEmpty { null } else care.everyMonths?.let { m -> last?.let { Days.plusMonths(it.date, m) } }
        val dueKm = if (care.fixed) care.dueKm else care.everyKm?.let { km -> last?.odometer?.plus(km) }
        val reading = entries.filter { it.odometer != null }.maxWithOrNull(FuelMath.ORDER)
        val leftDays = dueDate?.let { Days.between(today, it) }
        val leftKm = if (dueKm != null && reading != null) dueKm - reading.odometer!! else null
        val pace = Odometer.pace(entries, today)
        val byKm = when {
            leftKm == null -> null
            leftKm <= 0 -> today
            // 드물게 타는 차에서 몇십 년 뒤가 나오지 않게 10년 안의 일만 짐작한다.
            pace != null -> ceil(leftKm / pace).takeIf { it < 3_650 }?.let { maxOf(Days.plus(reading!!.date, it.toInt()), today) }
            else -> null
        }
        val expected = listOfNotNull(dueDate, byKm).minOrNull()
        val soonKm = minOf(1_000, (care.everyKm ?: 10_000) / 5)
        val level = when {
            dueDate == null && leftKm == null -> Level.UNKNOWN
            (leftDays ?: 0) < 0 || (leftKm ?: 1) <= 0 -> Level.OVERDUE
            (leftDays ?: 99) <= 30 || (leftKm ?: Int.MAX_VALUE) <= soonKm -> Level.SOON
            else -> Level.OK
        }
        val usedDays = if (last != null && dueDate != null && !care.fixed) Days.between(last.date, today).toFloat() / maxOf(Days.between(last.date, dueDate), 1) else 0f
        val usedKm = if (leftKm != null && care.everyKm != null && !care.fixed) 1f - leftKm.toFloat() / care.everyKm else 0f
        return CareStatus(care, last, dueDate, dueKm, leftDays, leftKm, expected, byKm != null && expected == byKm && byKm != dueDate, level, maxOf(usedDays, usedKm).coerceIn(0f, 1f))
    }

    /** 급한 것부터. */
    val URGENCY: Comparator<CareStatus> = compareBy({ it.level }, { it.expected ?: "9999" }, { it.care.id })

    /** "240km 남음 · 12일 남음". */
    fun left(s: CareStatus): String {
        val km = s.leftKm?.let { if (it > 0) "${Money.grouped(it.toLong())}km 남음" else if (it == 0) "지금 바꿀 때" else "${Money.grouped(-it.toLong())}km 지남" }
        val days = s.leftDays?.let { if (it > 0) "${days(it)} 남음" else if (it == 0) "오늘까지" else "${days(-it)} 지남" }
        return listOfNotNull(km, days).joinToString(" · ").ifEmpty { if (s.care.fixed) "정한 날이 없어요" else "마지막으로 바꾼 때를 적어 주세요" }
    }

    private fun days(n: Int) = if (n < 60) "${n}일" else "${n / 30}개월"

    /** 정한 날의 일을 끝낸다. 되풀이하는 일은 오늘을 지난 다음 날짜로 넘어간다. */
    fun complete(care: Care, today: String): Care {
        val months = care.everyMonths
        if (months == null || care.dueDate.isEmpty()) return care.copy(isDone = true)
        var times = 1
        while (Days.plusMonths(care.dueDate, months * times) <= today) times++
        return care.copy(dueDate = Days.plusMonths(care.dueDate, months * times))
    }
}
