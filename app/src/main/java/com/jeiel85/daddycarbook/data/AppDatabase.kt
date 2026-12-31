package com.jeiel85.daddycarbook.data

import android.content.Context
import android.database.Cursor
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.jeiel85.daddycarbook.domain.OldBook
import com.jeiel85.daddycarbook.domain.OldFuel
import com.jeiel85.daddycarbook.domain.OldReminder
import com.jeiel85.daddycarbook.domain.OldService
import com.jeiel85.daddycarbook.domain.OldVehicle

@Database(entities = [Car::class, Entry::class, Care::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LedgerDao

    companion object {
        const val NAME = "vehicle_management_db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: open(context.applicationContext, NAME).also { instance = it }
        }

        // 업그레이드 경로가 빠지면 장부를 비우는 대신 여는 데 실패해야 한다. 그래서 fallbackToDestructiveMigration을 쓰지 않는다.
        fun open(context: Context, name: String): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(FROM_1_TO_2).build()

        /** 1.0 장부를 옮긴다. 무엇을 어떻게 바꾸는지는 [OldBook]에 있다. */
        val FROM_1_TO_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val old = OldBook(
                    db.read("SELECT id, name, plateNumber, manufacturer, model, year, currentMileage, insuranceExpireDate, inspectionExpireDate, createdAt FROM vehicles") {
                        OldVehicle(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4), it.getInt(5), it.getInt(6), it.getString(7), it.getString(8), it.getLong(9))
                    },
                    db.read("SELECT vehicleId, type, date, mileage, cost, memo, nextDueDate, nextDueMileage FROM maintenance_records ORDER BY id") {
                        OldService(it.getLong(0), it.getString(1), it.getString(2), it.getInt(3), it.getLong(4), it.getString(5), it.getString(6), it.getInt(7))
                    },
                    db.read("SELECT vehicleId, date, amount, liters, mileage, memo FROM fuel_records ORDER BY id") {
                        OldFuel(it.getLong(0), it.getString(1), it.getLong(2), it.getDouble(3), it.getInt(4), it.getString(5))
                    },
                    db.read("SELECT vehicleId, title, dueDate, dueMileage, isDone FROM vehicle_reminders ORDER BY id") {
                        OldReminder(it.getLong(0), it.getString(1), it.getString(2), it.getInt(3), it.getInt(4) != 0)
                    },
                ).convert()

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cars` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `plate` TEXT NOT NULL, " +
                        "`maker` TEXT NOT NULL, `model` TEXT NOT NULL, `year` INTEGER NOT NULL, `fuel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `carId` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, `odometer` INTEGER, `amount` INTEGER NOT NULL, `volume` REAL, `full` INTEGER NOT NULL, `missed` INTEGER NOT NULL, " +
                        "`items` TEXT NOT NULL, `place` TEXT NOT NULL, `memo` TEXT NOT NULL, " +
                        "FOREIGN KEY(`carId`) REFERENCES `cars`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entries_carId` ON `entries` (`carId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cares` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `carId` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                        "`fixed` INTEGER NOT NULL, `everyKm` INTEGER, `everyMonths` INTEGER, `dueDate` TEXT NOT NULL, `dueKm` INTEGER, `isDone` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`carId`) REFERENCES `cars`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cares_carId` ON `cares` (`carId`)")

                old.cars.forEach {
                    db.execSQL("INSERT INTO cars (id, name, plate, maker, model, year, fuel, createdAt) VALUES (?,?,?,?,?,?,?,?)", arrayOf<Any?>(it.id, it.name, it.plate, it.maker, it.model, it.year, it.fuel.name, it.createdAt))
                }
                old.entries.forEach {
                    db.execSQL(
                        "INSERT INTO entries (carId, kind, date, odometer, amount, volume, full, missed, items, place, memo) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(it.carId, it.kind.name, it.date, it.odometer, it.amount, it.volume, if (it.full) 1 else 0, if (it.missed) 1 else 0, it.items, it.place, it.memo),
                    )
                }
                old.cares.forEach {
                    db.execSQL(
                        "INSERT INTO cares (carId, name, fixed, everyKm, everyMonths, dueDate, dueKm, isDone) VALUES (?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(it.carId, it.name, if (it.fixed) 1 else 0, it.everyKm, it.everyMonths, it.dueDate, it.dueKm, if (it.isDone) 1 else 0),
                    )
                }
                listOf("vehicles", "maintenance_records", "fuel_records", "vehicle_reminders").forEach { db.execSQL("DROP TABLE $it") }
            }
        }

        private fun <T> SupportSQLiteDatabase.read(sql: String, row: (Cursor) -> T): List<T> =
            query(sql).use { c -> buildList { while (c.moveToNext()) add(row(c)) } }
    }
}
