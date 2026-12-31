package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import java.math.BigDecimal
import java.math.RoundingMode

/** 가득 채운 주유에서 다음 가득 채운 주유까지. [entryId]는 구간을 끝낸 주유. */
data class Segment(val entryId: Long, val date: String, val km: Int, val volume: Double, val cost: Long) {
    val efficiency: Double get() = km / volume
}

object FuelMath {
    /** 날짜 순서. 같은 날이면 주행거리, 그다음은 적은 순서. */
    val ORDER: Comparator<Entry> = compareBy({ it.date }, { it.odometer ?: 0 }, { it.id })

    /**
     * 덜 채운 주유는 다음에 가득 채울 때 함께 센다. 빠뜨린 주유가 있거나 양·주행거리를 모르는 주유가 끼면 그 구간은 세지 않는다.
     * 틀린 연비를 보이느니 비워 두는 쪽이 낫다.
     */
    fun segments(entries: List<Entry>): List<Segment> {
        val found = mutableListOf<Segment>()
        var start: Entry? = null
        var volume = 0.0
        var cost = 0L
        for (e in entries.filter { it.kind == EntryKind.FUEL }.sortedWith(ORDER)) {
            if (e.missed) start = null
            if (e.volume == null) { start = null; continue }
            volume += e.volume
            cost += e.amount
            if (!e.full) continue
            val from = start?.odometer
            if (from != null && e.odometer != null && e.odometer > from && volume > 0) found += Segment(e.id, e.date, e.odometer - from, volume, cost)
            start = e.takeIf { it.odometer != null }
            volume = 0.0
            cost = 0
        }
        return found
    }

    /** 달린 거리를 모두 더해 넣은 양으로 나눈다. 구간마다의 연비를 평균 내면 짧은 구간이 너무 크게 잡힌다. */
    fun average(segments: List<Segment>): Double? = segments.takeIf { it.isNotEmpty() }?.let { all -> all.sumOf { it.km } / all.sumOf { it.volume } }

    fun one(value: Double): String = BigDecimal(value).setScale(1, RoundingMode.HALF_UP).toPlainString()

    /** "30.3", "40". 뒤에 붙는 0은 뗀다. */
    fun volume(value: Double): String =
        BigDecimal(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}

/** 금액·단가·양 가운데 둘을 적으면 나머지 하나를 채운다. [edited]는 손으로 적은 칸, 뒤가 최근. */
data class FillInput(val amount: String = "", val price: String = "", val volume: String = "", val edited: List<Field> = emptyList()) {
    enum class Field { AMOUNT, PRICE, VOLUME }

    /** 앱이 채운 칸. */
    val derived: Field? get() = if (edited.size < 2) null else Field.entries.first { it !in edited }

    fun edit(field: Field, text: String): FillInput {
        val next = with(field, text)
        if (text.isBlank()) {
            // 근거가 사라졌으니 앱이 채운 칸도 비운다.
            val stale = derived?.takeIf { it != field } ?: return next.copy(edited = edited - field)
            return next.with(stale, "").copy(edited = edited - field)
        }
        // 셋째 칸을 고치면 영수증에서 가장 확실한 금액을 남기고 나머지를 다시 계산한다.
        val others = edited - field
        val keep = if (others.size < 2) others else listOf(if (Field.AMOUNT in others) Field.AMOUNT else others.last())
        return next.copy(edited = keep + field).solve()
    }

    private fun with(field: Field, text: String) = when (field) {
        Field.AMOUNT -> copy(amount = text)
        Field.PRICE -> copy(price = text)
        Field.VOLUME -> copy(volume = text)
    }

    private fun solve(): FillInput {
        val target = derived ?: return this
        val a = amount.toBigDecimalOrNull()
        val p = price.toBigDecimalOrNull()
        val v = volume.toBigDecimalOrNull()
        fun ratio(x: BigDecimal?, y: BigDecimal?, scale: Int) = if (x == null || y == null || y.signum() <= 0) "" else x.divide(y, scale, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        return with(
            target,
            when (target) {
                Field.AMOUNT -> if (p == null || v == null) "" else p.multiply(v).setScale(0, RoundingMode.HALF_UP).toPlainString()
                Field.PRICE -> ratio(a, v, 0)
                Field.VOLUME -> ratio(a, p, 3)
            },
        )
    }
}

object Odometer {
    const val MAX = 9_999_999

    /** 앞뒤 기록과 맞지 않는 주행거리면 그 까닭을 알려 준다. 오타 하나로 연비와 교체 시기가 모두 틀어진다. */
    fun problem(entries: List<Entry>, date: String, odometer: Int, self: Long = 0): String? {
        val others = entries.filter { it.id != self && it.odometer != null }
        val before = others.filter { it.date < date }.maxByOrNull { it.odometer!! }
        val after = others.filter { it.date > date }.minByOrNull { it.odometer!! }
        return when {
            before != null && odometer < before.odometer!! -> "${Days.dotted(before.date)}에 ${Money.grouped(before.odometer.toLong())}km였어요"
            after != null && odometer > after.odometer!! -> "${Days.dotted(after.date)}에 ${Money.grouped(after.odometer.toLong())}km였어요"
            // 하루 1,500km를 넘게 달렸다면 자릿수를 잘못 적었을 가능성이 크다.
            before != null && odometer - before.odometer!! > 1_500L * maxOf(Days.between(before.date, date), 1) ->
                "${Days.dotted(before.date)} ${Money.grouped(before.odometer.toLong())}km에서 너무 많이 늘었어요"
            else -> null
        }
    }

    /** 하루에 달리는 거리. 최근 반년 기록으로 재고, 보름이 안 되는 기록으로는 재지 않는다. */
    fun pace(entries: List<Entry>, today: String): Double? {
        val readings = entries.filter { it.odometer != null }.sortedWith(FuelMath.ORDER)
        val last = readings.lastOrNull() ?: return null
        val since = Days.plus(today, -180)
        val first = readings.firstOrNull { it.date >= since && Days.between(it.date, last.date) >= 14 } ?: readings.lastOrNull { Days.between(it.date, last.date) >= 14 } ?: return null
        return ((last.odometer!! - first.odometer!!) / Days.between(first.date, last.date).toDouble()).takeIf { it > 0 }
    }
}
