package com.jeiel85.daddycarbook.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.jeiel85.daddycarbook.domain.Cares
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/** 1.0이 만든 표 그대로에서 시작해, 업데이트한 사용자의 장부가 하나도 빠지지 않는지 본다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val born = Calendar.getInstance().apply { clear(); set(2026, 0, 10, 12, 0) }.timeInMillis

    private fun version1(fill: SQLiteDatabase.() -> Unit): Ledger {
        val file = context.getDatabasePath("old.db").also { it.parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE vehicles (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, plateNumber TEXT NOT NULL, manufacturer TEXT NOT NULL, model TEXT NOT NULL, year INTEGER NOT NULL, currentMileage INTEGER NOT NULL, insuranceExpireDate TEXT NOT NULL, inspectionExpireDate TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE maintenance_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, type TEXT NOT NULL, date TEXT NOT NULL, mileage INTEGER NOT NULL, cost INTEGER NOT NULL, memo TEXT NOT NULL, nextDueDate TEXT NOT NULL, nextDueMileage INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE fuel_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, date TEXT NOT NULL, amount INTEGER NOT NULL, liters REAL NOT NULL, mileage INTEGER NOT NULL, memo TEXT NOT NULL)")
            db.execSQL("CREATE TABLE vehicle_reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, vehicleId INTEGER NOT NULL, title TEXT NOT NULL, dueDate TEXT NOT NULL, dueMileage INTEGER NOT NULL, isDone INTEGER NOT NULL)")
            db.fill()
            db.version = 1
        }
        val room = AppDatabase.open(context, "old.db")
        return try { runBlocking { LedgerRepository(room).snapshot() } } finally { room.close() }
    }

    @Test
    fun keepsCarsRecordsAndTurnsPlansIntoCares() {
        val ledger = version1 {
            execSQL("INSERT INTO vehicles VALUES (3,'아반떼','12가 3456','현대','아반떼 CN7',2022,42500,'2027-03-10','2027-08-01',$born)")
            execSQL("INSERT INTO maintenance_records VALUES (1,3,'엔진오일','2025-12-01',30000,80000,'5W-30','2026-12-01',40000)")
            execSQL("INSERT INTO maintenance_records VALUES (2,3,'엔진오일','2026-06-01',38000,90000,'','2027-06-01',48000)")
            execSQL("INSERT INTO maintenance_records VALUES (3,3,'와이퍼','2026-07-01',0,0,'','',0)")
            execSQL("INSERT INTO fuel_records VALUES (1,3,'2026-10-01',65000,40.5,42000,'셀프')")
            execSQL("INSERT INTO fuel_records VALUES (2,3,'2026-10-20',50000,0.0,0,'')")
            execSQL("INSERT INTO vehicle_reminders VALUES (1,3,'자동차 보험 갱신 (만기 2주 전)','2027-02-24',0,0)")
            execSQL("INSERT INTO vehicle_reminders VALUES (2,3,'정기 자동차 검사 준비','2027-07-01',0,0)")
            execSQL("INSERT INTO vehicle_reminders VALUES (3,3,'엔진오일 교체 알람','2027-06-01',48000,0)")
            execSQL("INSERT INTO vehicle_reminders VALUES (4,3,'타이어 마모도 확인 및 위치 교환','2027-01-10',50000,0)")
            execSQL("INSERT INTO vehicle_reminders VALUES (5,3,'썬팅 보증 끝','2026-03-01',0,1)")
        }
        assertEquals(Car(3, "아반떼", "12가 3456", "현대", "아반떼 CN7", 2022, Fuel.GASOLINE, born), ledger.cars.single())
        assertEquals(
            setOf(
                Entry(carId = 3, kind = EntryKind.SERVICE, date = "2025-12-01", odometer = 30_000, amount = 80_000, items = "엔진오일", memo = "5W-30"),
                Entry(carId = 3, kind = EntryKind.SERVICE, date = "2026-06-01", odometer = 38_000, amount = 90_000, items = "엔진오일"),
                Entry(carId = 3, kind = EntryKind.SERVICE, date = "2026-07-01", items = "와이퍼"),
                Entry(carId = 3, kind = EntryKind.FUEL, date = "2026-10-01", odometer = 42_000, amount = 65_000, volume = 40.5, memo = "셀프"),
                Entry(carId = 3, kind = EntryKind.FUEL, date = "2026-10-20", amount = 50_000),
                // 차에 적힌 주행거리가 기록보다 크다. 언제 고쳤는지는 모르니 마지막 기록 날짜로 남긴다.
                Entry(carId = 3, kind = EntryKind.ODO, date = "2026-10-20", odometer = 42_500),
            ),
            ledger.entries.map { it.copy(id = 0) }.toSet(),
        )
        assertEquals(6, ledger.entries.size)
        assertEquals(
            listOf(
                Care(carId = 3, name = "엔진오일", everyKm = 10_000, everyMonths = 12),
                Care(carId = 3, name = Cares.INSURANCE, fixed = true, everyMonths = 12, dueDate = "2027-03-10"),
                Care(carId = 3, name = Cares.INSPECTION, fixed = true, everyMonths = 24, dueDate = "2027-08-01"),
                Care(carId = 3, name = "타이어 마모도 확인 및 위치 교환", fixed = true, dueDate = "2027-01-10", dueKm = 50_000),
                Care(carId = 3, name = "썬팅 보증 끝", fixed = true, dueDate = "2026-03-01", isDone = true),
            ),
            ledger.cares.map { it.copy(id = 0) },
        )
    }

    @Test
    fun recordsWithoutACarAndBrokenDatesSurvive() {
        val ledger = version1 {
            execSQL("INSERT INTO vehicles VALUES (1,'차','','','',0,0,'','언젠가',$born)")
            execSQL("INSERT INTO fuel_records VALUES (1,1,'2026-13-45',50000,30.0,1000,'')")
            execSQL("INSERT INTO fuel_records VALUES (2,9,'2026-05-05',40000,25.0,2000,'')")
            execSQL("INSERT INTO vehicle_reminders VALUES (1,1,'정기 자동차 검사 준비','',0,0)")
        }
        assertEquals(listOf(1L to "차", 9L to "이름 없는 차"), ledger.cars.map { it.id to it.name })
        assertEquals(setOf(Triple(1L, "2026-01-10", 50_000L), Triple(9L, "2026-05-05", 40_000L)), ledger.entries.map { Triple(it.carId, it.date, it.amount) }.toSet())
        // 검사 날짜를 읽지 못해 대신할 것이 없으면 원래 알림을 버리지 않는다.
        assertEquals("정기 자동차 검사 준비", ledger.cares.single().name)
    }

    @Test
    fun emptyBookOpens() = assertTrue(version1 { }.isEmpty)
}
