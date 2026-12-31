package com.jeiel85.daddycarbook.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jeiel85.daddycarbook.domain.ImportRow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LedgerRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
    private val repo = LedgerRepository(db)

    @After fun close() = db.close()

    private fun fuel(car: Long, date: String, amount: Long) = Entry(carId = car, kind = EntryKind.FUEL, date = date, amount = amount)

    @Test
    fun editingACarKeepsItsRecords() = runBlocking {
        // 예전에는 차를 고쳐 저장하면 REPLACE가 그 차의 기록까지 지울 수 있었다.
        val id = repo.addCar(Car(name = "차"), "2026-01-01", 100, listOf(Care(carId = 0, name = "엔진오일", everyKm = 10_000)))
        repo.saveEntry(fuel(id, "2026-01-02", 1))
        repo.updateCar(repo.snapshot().cars.single().copy(name = "새 이름"))
        val after = repo.snapshot()
        assertEquals("새 이름", after.cars.single().name)
        assertEquals(2, after.entries.size)
        assertEquals(id, after.cares.single().carId)
    }

    @Test
    fun deletingACarOnlyTouchesItAndCanBeUndone() = runBlocking {
        val a = repo.addCar(Car(name = "가"), "2026-01-01", 100, listOf(Care(carId = 0, name = "와이퍼", everyMonths = 12)))
        repo.addCar(Car(name = "나"), "2026-01-01", 200, emptyList())
        val before = repo.snapshot()
        val removed = repo.deleteCar(before.cars.first { it.id == a })
        assertEquals(listOf("나"), repo.snapshot().cars.map { it.name })
        assertEquals(1, repo.snapshot().entries.size)
        repo.putBack(removed)
        assertEquals(before, repo.snapshot())
    }

    @Test
    fun importingTwiceAddsNothingButKeepsRealRepeats() = runBlocking {
        val car = repo.addCar(Car(name = "가"), "2026-01-01", null, emptyList())
        val rows = listOf(ImportRow(fuel(0, "2026-02-01", 5)), ImportRow(fuel(0, "2026-02-01", 5)), ImportRow(fuel(0, "2026-02-01", 7), "새 차"), ImportRow(fuel(0, "2026-02-02", 7), "가"))
        assertEquals(ImportResult(4, 0), repo.importRows(rows, car))
        assertEquals(ImportResult(0, 4), repo.importRows(rows, car))
        assertEquals(ImportResult(1, 0), repo.importRows(listOf(ImportRow(fuel(0, "2026-02-01", 5).copy(memo = "다름"))), car))
        assertEquals(listOf("가", "새 차"), repo.snapshot().cars.map { it.name })
        assertEquals(5, repo.snapshot().entries.size)
    }

    @Test
    fun renamingACareKeepsItsHistory() = runBlocking {
        val car = repo.addCar(Car(name = "가"), "2026-01-01", null, listOf(Care(carId = 0, name = "엔진오일", everyKm = 10_000)))
        repo.saveEntry(Entry(carId = car, kind = EntryKind.SERVICE, date = "2026-02-01", items = "와이퍼\n엔진오일"))
        repo.saveCare(repo.snapshot().cares.single().copy(name = "합성 엔진오일"))
        assertEquals("와이퍼\n합성 엔진오일", repo.snapshot().entries.single().items)
    }

    @Test
    fun replaceAllLeavesNothingBehind() = runBlocking {
        repo.addCar(Car(name = "가"), "2026-01-01", 100, listOf(Care(carId = 0, name = "와이퍼", everyMonths = 12)))
        repo.replaceAll(Ledger())
        assertTrue(repo.snapshot().run { cars.isEmpty() && entries.isEmpty() && cares.isEmpty() })
    }
}
