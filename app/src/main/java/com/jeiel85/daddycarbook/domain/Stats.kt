package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.EntryKind

data class Share(val name: String, val kind: EntryKind, val amount: Long)

/** 한 해 동안 쓴 돈과 달린 거리. */
class YearStats(car: CarBook, val year: Int) {
    private val entries = car.entries.filter { it.date.startsWith("$year-") }
    val total: Long = entries.sumOf { it.amount }
    /** 1월부터 12월까지. */
    val months: List<Long> = (1..12).map { m -> entries.filter { it.date.substring(5, 7).toInt() == m }.sumOf { it.amount } }
    val km: Int = car.distance("$year-01-01", "$year-12-31")
    val volume: Double = entries.sumOf { it.volume ?: 0.0 }
    /** 1km를 달리는 데 든 돈. 거리가 너무 짧으면 뜻이 없어 내지 않는다. */
    val perKm: Long? = if (km >= 100 && total > 0) Math.round(total.toDouble() / km) else null
    /** 많이 쓴 순서. 지출은 종류별로 나눈다. */
    val shares: List<Share> = entries.filter { it.amount > 0 }
        .groupBy { it.kind to if (it.kind == EntryKind.COST) it.items.ifBlank { "기타" } else if (it.kind == EntryKind.FUEL) car.car.fuel.verb else it.kind.label }
        .map { (key, list) -> Share(key.second, key.first, list.sumOf { it.amount }) }.sortedByDescending { it.amount }

    companion object {
        fun years(car: CarBook): List<Int> = (car.entries.map { it.date.take(4).toInt() } + car.today.take(4).toInt()).distinct().sortedDescending()
    }
}
