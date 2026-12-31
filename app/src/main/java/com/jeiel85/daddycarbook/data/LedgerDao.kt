package com.jeiel85.daddycarbook.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** 넣기에 REPLACE를 쓰지 않는다. 같은 번호의 차를 바꿔 넣으면 외래 키 때문에 그 차의 기록이 함께 지워진다. */
@Dao
interface LedgerDao {
    @Query("SELECT * FROM cars ORDER BY id") fun cars(): Flow<List<Car>>
    @Query("SELECT * FROM entries ORDER BY date DESC, odometer DESC, id DESC") fun entries(): Flow<List<Entry>>
    @Query("SELECT * FROM cares ORDER BY id") fun cares(): Flow<List<Care>>

    @Query("SELECT * FROM cars ORDER BY id") suspend fun carsOnce(): List<Car>
    @Query("SELECT * FROM entries ORDER BY date DESC, odometer DESC, id DESC") suspend fun entriesOnce(): List<Entry>
    @Query("SELECT * FROM cares ORDER BY id") suspend fun caresOnce(): List<Care>

    @Insert suspend fun insert(car: Car): Long
    @Insert suspend fun insert(entry: Entry): Long
    @Insert suspend fun insert(care: Care): Long
    @Insert suspend fun insertCars(cars: List<Car>)
    @Insert suspend fun insertEntries(entries: List<Entry>)
    @Insert suspend fun insertCares(cares: List<Care>)

    @Update suspend fun update(car: Car)
    @Update suspend fun update(entry: Entry)
    @Update suspend fun update(care: Care)

    @Delete suspend fun delete(car: Car)
    @Delete suspend fun delete(entry: Entry)
    @Delete suspend fun delete(care: Care)

    @Query("DELETE FROM cars") suspend fun clear()
}
