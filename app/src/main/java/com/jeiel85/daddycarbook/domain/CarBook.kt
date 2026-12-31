package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Ledger

/** 화면이 그대로 그릴 수 있게 정리한 장부. */
class Book(val ledger: Ledger, val today: String) {
    val cars: List<CarBook> = ledger.cars.map { CarBook(it, ledger, today) }

    fun car(id: Long): CarBook? = cars.firstOrNull { it.car.id == id } ?: cars.firstOrNull()
}

/** 차 한 대의 장부. */
class CarBook(val car: Car, ledger: Ledger, val today: String) {
    /** 최근 것부터. */
    val entries: List<Entry> = ledger.entries.filter { it.carId == car.id }.sortedWith(FuelMath.ORDER.reversed())
    val segments: List<Segment> = FuelMath.segments(entries)
    val segmentOf: Map<Long, Segment> = segments.associateBy { it.entryId }
    val average: Double? = FuelMath.average(segments)
    val reading: Entry? = entries.firstOrNull { it.odometer != null }
    val cares: List<CareStatus> = ledger.cares.filter { it.carId == car.id && !it.isDone }.map { Cares.status(it, entries, today) }.sortedWith(Cares.URGENCY)
    val doneCares = ledger.cares.filter { it.carId == car.id && it.isDone }
    val unit: String get() = car.fuel.unit

    fun month(prefix: String): Long = entries.filter { it.date.startsWith(prefix) }.sumOf { it.amount }

    /** 기간 안에서 달린 거리. 기간 바로 앞의 마지막 주행거리부터 센다. */
    fun distance(from: String, to: String): Int {
        val readings = entries.filter { it.odometer != null }
        val end = readings.filter { it.date <= to }.maxOfOrNull { it.odometer!! } ?: return 0
        val start = readings.filter { it.date < from }.maxOfOrNull { it.odometer!! } ?: readings.filter { it.date in from..to }.minOfOrNull { it.odometer!! } ?: return 0
        return maxOf(end - start, 0)
    }

    /** 자주 가는 곳을 많이 간 순서로. */
    fun places(kind: EntryKind): List<String> =
        entries.filter { it.kind == kind && it.place.isNotBlank() }.groupingBy { it.place }.eachCount().entries.sortedByDescending { it.value }.map { it.key }.take(4)
}

fun Entry.title(car: Car): String = when (kind) {
    EntryKind.FUEL -> place.ifBlank { car.fuel.verb }
    EntryKind.ODO -> "주행거리 확인"
    else -> itemList.joinToString(", ").ifBlank { kind.label }
}

val COST_CATEGORIES = listOf("보험", "세금", "주차", "통행료", "세차", "용품", "과태료", "기타")
