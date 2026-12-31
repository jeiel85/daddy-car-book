package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.domain.FillInput.Field
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FuelMathTest {
    private var next = 0L
    private fun fuel(day: Int, km: Int?, liters: Double?, full: Boolean = true, missed: Boolean = false, amount: Long = 1_000) =
        Entry(++next, 1, EntryKind.FUEL, "2026-01-${day.toString().padStart(2, '0')}", km, amount, liters, full, missed)

    private fun kms(vararg entries: Entry) = FuelMath.segments(entries.toList()).map { it.km to it.volume }

    @Test
    fun firstFullTankOnlyMarksTheStart() = assertEquals(emptyList<Any>(), kms(fuel(1, 1_000, 40.0)))

    @Test
    fun fullToFull() = assertEquals(listOf(500 to 40.0, 300 to 20.0), kms(fuel(1, 1_000, 30.0), fuel(10, 1_500, 40.0), fuel(20, 1_800, 20.0)))

    @Test
    fun partialFillsAreCountedWithTheNextFullTank() {
        val s = FuelMath.segments(listOf(fuel(1, 1_000, 30.0), fuel(5, 1_200, 10.0, full = false, amount = 15_000), fuel(9, 1_600, 30.0, amount = 45_000))).single()
        assertEquals(600, s.km)
        assertEquals(15.0, s.efficiency, 1e-9)
        assertEquals(60_000L, s.cost)
    }

    @Test
    fun aMissedFillThrowsTheSegmentAway() =
        assertEquals(listOf(400 to 25.0), kms(fuel(1, 1_000, 30.0), fuel(10, 2_000, 30.0, missed = true), fuel(20, 2_400, 25.0)))

    @Test
    fun unknownVolumeOrOdometerNeverMakesAWrongNumber() {
        assertEquals(emptyList<Any>(), kms(fuel(1, 1_000, 30.0), fuel(5, 1_300, null), fuel(9, 1_600, 30.0)))
        assertEquals(emptyList<Any>(), kms(fuel(1, 1_000, 30.0), fuel(5, null, 20.0), fuel(9, 1_600, 30.0)))
        assertEquals(emptyList<Any>(), kms(fuel(1, 2_000, 30.0), fuel(5, 1_000, 20.0)))
    }

    @Test
    fun orderOfEntryDoesNotMatter() = assertEquals(listOf(500 to 40.0), kms(fuel(10, 1_500, 40.0), fuel(1, 1_000, 30.0)))

    @Test
    fun averageIsTotalDistanceOverTotalVolume() {
        val all = FuelMath.segments(listOf(fuel(1, 0, 1.0), fuel(2, 1_000, 100.0), fuel(3, 1_020, 1.0)))
        // 구간 평균(10과 20의 평균 15)이 아니라 1020/101이다.
        assertEquals(1_020 / 101.0, FuelMath.average(all)!!, 1e-9)
        assertNull(FuelMath.average(emptyList()))
    }

    @Test
    fun twoOfThreeFieldsFillTheThird() {
        assertEquals("30.303", FillInput().edit(Field.AMOUNT, "50000").edit(Field.PRICE, "1650").volume)
        assertEquals("1650", FillInput().edit(Field.AMOUNT, "50000").edit(Field.VOLUME, "30.303").price)
        assertEquals("49500", FillInput().edit(Field.PRICE, "1650").edit(Field.VOLUME, "30").amount)
    }

    @Test
    fun correctingTheThirdFieldKeepsTheAmountPaid() {
        val f = FillInput().edit(Field.VOLUME, "30").edit(Field.AMOUNT, "50000").edit(Field.PRICE, "1700")
        assertEquals("50000", f.amount)
        assertEquals("29.412", f.volume)
    }

    @Test
    fun clearingAFieldAlsoClearsWhatWasCalculatedFromIt() {
        val f = FillInput().edit(Field.AMOUNT, "50000").edit(Field.PRICE, "1650").edit(Field.PRICE, "")
        assertEquals(FillInput(amount = "50000", edited = listOf(Field.AMOUNT)), f)
        assertEquals("", FillInput().edit(Field.AMOUNT, "50000").edit(Field.PRICE, "0").volume)
    }

    @Test
    fun odometerProblems() {
        val book = listOf(fuel(1, 10_000, null), fuel(20, 11_000, null))
        assertNull(Odometer.problem(book, "2026-01-10", 10_500))
        assertNotNull(Odometer.problem(book, "2026-01-10", 9_000))
        assertNotNull(Odometer.problem(book, "2026-01-10", 11_500))
        assertNotNull(Odometer.problem(book, "2026-01-25", 110_500)) // 0을 하나 더 침
        assertNull(Odometer.problem(book, "2026-01-20", 10_990)) // 같은 날은 순서를 모른다
        assertNull(Odometer.problem(book, "2026-01-01", 9_000, self = book[0].id)) // 고치는 기록 자신과는 견주지 않는다
    }

    @Test
    fun paceNeedsTwoWeeksOfReadings() {
        assertNull(Odometer.pace(listOf(fuel(1, 0, null), fuel(5, 400, null)), "2026-01-06"))
        assertEquals(50.0, Odometer.pace(listOf(fuel(1, 1_000, null), fuel(21, 2_000, null)), "2026-01-22")!!, 1e-9)
    }
}
