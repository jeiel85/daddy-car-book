package com.jeiel85.daddycarbook.data

import androidx.room.withTransaction
import com.jeiel85.daddycarbook.domain.ImportRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class ImportResult(val added: Int, val duplicates: Int)

class LedgerRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    val ledger: Flow<Ledger> = combine(dao.cars(), dao.entries(), dao.cares(), ::Ledger)

    suspend fun snapshot(): Ledger = db.withTransaction { Ledger(dao.carsOnce(), dao.entriesOnce(), dao.caresOnce()) }

    /** 새 차는 첫 주행거리와 챙길 일을 함께 만든다. */
    suspend fun addCar(car: Car, date: String, odometer: Int?, cares: List<Care>): Long = db.withTransaction {
        val id = dao.insert(car)
        if (odometer != null) dao.insert(Entry(carId = id, kind = EntryKind.ODO, date = date, odometer = odometer))
        dao.insertCares(cares.map { it.copy(carId = id) })
        id
    }

    suspend fun updateCar(car: Car) = dao.update(car)

    /** 차와 딸린 기록을 지우고, 되돌릴 수 있게 지운 것을 돌려준다. */
    suspend fun deleteCar(car: Car): Ledger = db.withTransaction {
        val removed = Ledger(listOf(car), dao.entriesOnce().filter { it.carId == car.id }, dao.caresOnce().filter { it.carId == car.id })
        dao.delete(car)
        removed
    }

    suspend fun putBack(removed: Ledger) = db.withTransaction {
        dao.insertCars(removed.cars)
        dao.insertEntries(removed.entries)
        dao.insertCares(removed.cares)
    }

    suspend fun saveEntry(entry: Entry): Long = if (entry.id == 0L) dao.insert(entry) else entry.id.also { dao.update(entry) }
    suspend fun restoreEntry(entry: Entry) { dao.insert(entry) }
    suspend fun deleteEntry(entry: Entry) = dao.delete(entry)

    /** 이름을 바꾸면 지난 정비 기록의 항목 이름도 함께 바꾼다. 마지막으로 바꾼 때를 이름으로 찾기 때문이다. */
    suspend fun saveCare(care: Care): Long = db.withTransaction {
        if (care.id == 0L) return@withTransaction dao.insert(care)
        val before = dao.caresOnce().first { it.id == care.id }
        if (!before.fixed && before.name != care.name) {
            dao.entriesOnce().filter { it.carId == care.carId && it.kind == EntryKind.SERVICE && before.name in it.itemList }
                .forEach { dao.update(it.copy(items = it.itemList.map { name -> if (name == before.name) care.name else name }.distinct().joinToString("\n"))) }
        }
        dao.update(care)
        care.id
    }
    suspend fun restoreCare(care: Care) { dao.insert(care) }
    suspend fun deleteCare(care: Care) = dao.delete(care)

    suspend fun replaceAll(ledger: Ledger) = db.withTransaction { dao.clear(); putBack(ledger) }

    /**
     * 표에서 읽은 줄을 더한다. 차 이름이 적혀 있으면 같은 이름의 차에(없으면 새로 만들어), 아니면 [carId]의 차에 넣는다.
     * 모든 칸이 똑같은 기록은 건너뛰므로 같은 파일을 두 번 가져와도 늘어나지 않는다.
     */
    suspend fun importRows(rows: List<ImportRow>, carId: Long): ImportResult = db.withTransaction {
        val cars = dao.carsOnce().associate { it.name to it.id }.toMutableMap()
        val existing = dao.entriesOnce().groupingBy { it.copy(id = 0) }.eachCount().toMutableMap()
        var added = 0
        var duplicates = 0
        for (row in rows) {
            val target = if (row.car.isBlank()) carId else cars.getOrPut(row.car) { dao.insert(Car(name = row.car)) }
            val entry = row.entry.copy(id = 0, carId = target)
            val left = existing[entry] ?: 0
            if (left > 0) { existing[entry] = left - 1; duplicates++ } else { dao.insert(entry); added++ }
        }
        ImportResult(added, duplicates)
    }
}
