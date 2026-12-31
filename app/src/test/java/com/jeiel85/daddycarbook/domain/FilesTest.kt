package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Fuel
import com.jeiel85.daddycarbook.data.Ledger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 백업, CSV, 표 가져오기. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class FilesTest {
    private val ledger = Ledger(
        listOf(Car(1, "아반떼", "12가 3456", "현대", "CN7", 2022, Fuel.GASOLINE, 5), Car(2, "=차,\"둘\"", fuel = Fuel.EV, createdAt = 6)),
        listOf(
            Entry(1, 1, EntryKind.FUEL, "2026-12-01", 42_000, 65_000, 40.5, full = false, missed = true, place = "한마음주유소", memo = "비, 옴"),
            Entry(2, 1, EntryKind.SERVICE, "2026-12-02", 42_100, 95_000, items = "엔진오일\n에어컨 필터", place = "블루핸즈"),
            Entry(3, 1, EntryKind.COST, "2026-12-03", null, 3_000, items = "주차", memo = "두 줄\n메모"),
            Entry(4, 2, EntryKind.ODO, "2026-12-04", 500),
        ),
        listOf(Care(1, 1, "엔진오일", everyKm = 10_000, everyMonths = 12), Care(2, 1, Cares.INSURANCE, true, null, 12, "2027-03-10", 50_000, true)),
    )

    @Test
    fun backupRoundTrip() = assertEquals(ledger, BackupJson.read(BackupJson.write(ledger, 1)))

    @Test
    fun damagedBackupsAreRefused() {
        val good = BackupJson.write(ledger, 1)
        listOf(
            "", "[]", "{\"app\":\"other\",\"version\":1}", good.dropLast(20), good.replace("\"version\":1", "\"version\":9"), good.replace("2026-12-01", "2026-13-01"),
            good.replace("\"carId\":2", "\"carId\":7"), good.replace("\"FUEL\"", "\"FUEEL\""), good.replace("\"amount\":65000", "\"amount\":-1"),
        ).forEach { assertThrows(it.take(60), BackupFormatException::class.java) { BackupJson.read(it) } }
    }

    @Test
    fun ownCsvComesBackTheSame() {
        val preview = TableImport.read(Csv.write(ledger).toByteArray(), "2026-12-31")
        assertEquals(emptyList<SkippedRow>(), preview.skipped)
        assertEquals(ledger.entries.map { it.copy(id = 0, carId = 0) }, preview.rows.map { it.entry })
        assertEquals(listOf("아반떼", "아반떼", "아반떼", "=차,\"둘\""), preview.rows.map { it.car })
    }

    @Test
    fun csvCellsCannotRunAsFormulas() = assertTrue(Csv.write(ledger).contains("\"'=차,"))

    @Test
    fun readsWhatVersionOneExported() {
        val old = "\uFEFF=== 차량 목록 ===\nID,차량명,등록번호,제조사,모델명,연식,현재주행거리(km),보험만기일,검사만기일\n3,아반떼,12가,현대,CN7,2022,42500,2027-03-10,\n\n\n" +
            "=== 정비 기록 목록 ===\nID,차량ID,정비종류,정비일자,수행시주행거리(km),비용(원),다음교체기한,다음교체주행거리(km),메모\n1,3,엔진오일,2026-06-01,38000,90000,2027-06-01,48000,\"5W, 30\"\n\n\n" +
            "=== 주유 기록 목록 ===\nID,차량ID,주유일자,주유소금액(원),리터(L),주행거리(km),메모\n1,3,2026-10-01,65000,40.5,42000,셀프\n2,3,2026-10-20,50000,0.0,42300,\n"
        val preview = TableImport.read(old.toByteArray(), "2026-12-31")
        assertEquals(emptyList<SkippedRow>(), preview.skipped)
        assertEquals(
            listOf(
                Entry(carId = 0, kind = EntryKind.SERVICE, date = "2026-06-01", odometer = 38_000, amount = 90_000, items = "엔진오일", memo = "5W, 30"),
                Entry(carId = 0, kind = EntryKind.FUEL, date = "2026-10-01", odometer = 42_000, amount = 65_000, volume = 40.5, memo = "셀프"),
                // 1.0은 리터를 비운 주유를 0.0으로 적었다.
                Entry(carId = 0, kind = EntryKind.FUEL, date = "2026-10-20", odometer = 42_300, amount = 50_000),
            ),
            preview.rows.map { it.entry },
        )
        assertTrue(preview.rows.all { it.car == "아반떼" })
    }

    @Test
    fun readsOtherPeoplesTables() {
        val korean = TableImport.read("내 차계부\n일자,계기판,주유금액,주유량,주유소\n2026.3.5,\"12,345 km\",5만원,30.5L,행복주유소\n언젠가,1,1,1,\n3/9,12800,\"40,00\",25,\n".toByteArray(), "2026-12-31")
        assertEquals(Entry(carId = 0, kind = EntryKind.FUEL, date = "2026-03-05", odometer = 12_345, amount = 50_000, volume = 30.5, place = "행복주유소"), korean.rows.single().entry)
        assertEquals(listOf(4, 5), korean.skipped.map { it.line })
        val english = TableImport.read("Date,Odometer (km),Volume,Price / L,Full tank\n2026-03-05,12345,30,1650,no\n".toByteArray(), "2026-12-31").rows.single().entry
        assertEquals(49_500L to false, english.amount to english.full)
        // 쉼표 소수점을 지워 30.5를 305로 읽지 않는다.
        assertEquals(1, TableImport.read("날짜,금액,주유량\n2026-03-05,1000,\"30,5\"\n".toByteArray(), "2026-12-31").skipped.size)
    }

    @Test
    fun aTableWithoutKnownTitlesIsRefused() {
        assertThrows(BackupFormatException::class.java) { TableImport.read("a,b\n1,2\n".toByteArray(), "2026-12-31") }
    }

    @Test
    fun yearStatsSplitCostsAndCountDistanceFromTheYearBefore() {
        val l = Ledger(
            listOf(Car(1, "차")),
            listOf(
                Entry(1, 1, EntryKind.ODO, "2025-12-20", 1_000), Entry(2, 1, EntryKind.FUEL, "2026-02-01", 2_000, 60_000, 40.0),
                Entry(3, 1, EntryKind.COST, "2026-02-03", null, 40_000, items = "세차"), Entry(4, 1, EntryKind.FUEL, "2026-05-01", 3_000, 100_000, 60.0),
            ),
        )
        val s = YearStats(CarBook(l.cars[0], l, "2026-12-31"), 2026)
        assertEquals(200_000L, s.total)
        assertEquals(2_000, s.km)
        assertEquals(100L, s.perKm)
        assertEquals(listOf(0L, 100_000L, 0L, 0L, 100_000L), s.months.take(5))
        assertEquals(listOf("주유" to 160_000L, "세차" to 40_000L), s.shares.map { it.name to it.amount })
    }
}
