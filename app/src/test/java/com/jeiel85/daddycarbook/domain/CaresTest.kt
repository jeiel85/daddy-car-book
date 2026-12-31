package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaresTest {
    private val oil = Care(1, 1, "엔진오일", everyKm = 10_000, everyMonths = 12)
    private fun service(date: String, km: Int?, items: String = "엔진오일") = Entry(kind = EntryKind.SERVICE, carId = 1, date = date, odometer = km, items = items)
    private fun odo(date: String, km: Int) = Entry(kind = EntryKind.ODO, carId = 1, date = date, odometer = km)

    @Test
    fun distanceComesFirstWhenDrivingALot() {
        val s = Cares.status(oil, listOf(service("2026-07-01", 20_000), odo("2026-12-28", 29_000)), "2026-12-31")
        assertEquals(30_000, s.dueKm)
        assertEquals(1_000, s.leftKm)
        assertEquals("2027-07-01", s.dueDate)
        assertEquals(Level.SOON, s.level)
        // 180일에 9,000km, 하루 50km씩이니 1,000km는 20일 뒤.
        assertEquals("2027-01-17", s.expected)
        assertTrue(s.guessed)
    }

    @Test
    fun timeComesFirstWhenDrivingLittle() {
        val s = Cares.status(oil, listOf(service("2026-01-15", 20_000), odo("2026-12-28", 21_000)), "2026-12-31")
        assertEquals("2027-01-15", s.expected)
        assertFalse(s.guessed)
        assertEquals(Level.SOON, s.level)
    }

    @Test
    fun levels() {
        fun level(date: String, km: Int, now: Int) = Cares.status(oil, listOf(service(date, km), odo("2026-12-31", now)), "2026-12-31").level
        assertEquals(Level.OK, level("2026-12-01", 20_000, 21_000))
        assertEquals(Level.OVERDUE, level("2025-12-30", 20_000, 21_000))
        assertEquals(Level.OVERDUE, level("2026-12-01", 20_000, 30_000))
        assertEquals(Level.UNKNOWN, Cares.status(oil, listOf(odo("2026-12-31", 5)), "2026-12-31").level)
    }

    @Test
    fun newestServiceWithTheItemCounts() {
        val s = Cares.status(oil, listOf(service("2026-05-01", 9_000), service("2026-11-01", 15_000, "와이퍼\n엔진오일"), service("2026-12-01", 16_000, "엔진오일 점검")), "2026-12-31")
        assertEquals("2026-11-01", s.last!!.date)
    }

    @Test
    fun serviceWithoutOdometerStillCountsTheMonths() {
        val s = Cares.status(oil, listOf(service("2026-12-01", null)), "2026-12-31")
        assertNull(s.dueKm)
        assertEquals("2027-12-01", s.dueDate)
        assertEquals(Level.OK, s.level)
    }

    @Test
    fun finishingARepeatingDayMovesItPastToday() {
        val insurance = Care(2, 1, Cares.INSURANCE, fixed = true, everyMonths = 12, dueDate = "2024-02-29")
        assertEquals("2027-02-28", Cares.complete(insurance, "2026-12-31").dueDate)
        // 만기 전에 미리 갱신해도 한 해만 넘어간다.
        assertEquals("2028-03-01", Cares.complete(insurance.copy(dueDate = "2027-03-01"), "2026-12-31").dueDate)
        assertTrue(Cares.complete(insurance.copy(everyMonths = null), "2026-12-31").isDone)
    }

    @Test
    fun wording() {
        fun left(km: Int?, days: Int?) = Cares.left(CareStatus(oil, null, null, null, days, km, null, false, Level.OK, 0f))
        assertEquals("1,200km 남음 · 12일 남음", left(1_200, 12))
        assertEquals("300km 지남 · 3개월 남음", left(-300, 95))
        assertEquals("오늘까지", left(null, 0))
        assertEquals("마지막으로 바꾼 때를 적어 주세요", left(null, null))
    }

    @Test
    fun monthArithmetic() {
        assertEquals("2027-02-28", Days.plusMonths("2026-12-31", 2))
        assertEquals("2026-01-31", Days.plusMonths("2025-12-31", 1))
        assertEquals(12, Days.monthsBetween("2025-12-01", "2026-12-01"))
        assertEquals(6, Days.monthsBetween("2026-01-01", "2026-07-03"))
        assertEquals("1월 중순", Days.rough("2026-01-15", "2026-12-31"))
        assertEquals("2027년 3월 말", Days.rough("2027-03-25", "2026-12-31"))
    }
}
