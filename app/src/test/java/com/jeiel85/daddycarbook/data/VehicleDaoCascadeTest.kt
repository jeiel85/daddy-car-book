package com.jeiel85.daddycarbook.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jeiel85.daddycarbook.data.database.VehicleDatabase
import com.jeiel85.daddycarbook.data.model.FuelRecord
import com.jeiel85.daddycarbook.data.model.MaintenanceRecord
import com.jeiel85.daddycarbook.data.model.Vehicle
import com.jeiel85.daddycarbook.data.model.VehicleReminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VehicleDaoCascadeTest {

    private lateinit var db: VehicleDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, VehicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun vehicle(name: String) = Vehicle(
        name = name, plateNumber = "", manufacturer = "", model = "", year = 2022,
        currentMileage = 0, insuranceExpireDate = "", inspectionExpireDate = ""
    )

    @Test
    fun deleteVehicleWithRecords_removesOnlyThatVehiclesRecords() = runBlocking {
        val dao = db.vehicleDao()
        val keepId = dao.insertVehicle(vehicle("남길 차"))
        val dropId = dao.insertVehicle(vehicle("지울 차"))
        for (id in listOf(keepId, dropId)) {
            dao.insertFuelRecord(FuelRecord(vehicleId = id, date = "2026-12-01", amount = 50000, liters = 30.0, mileage = 100, memo = ""))
            dao.insertMaintenanceRecord(MaintenanceRecord(vehicleId = id, type = "엔진오일", date = "2026-12-01", mileage = 100, cost = 1, memo = "", nextDueDate = "", nextDueMileage = 0))
            dao.insertReminder(VehicleReminder(vehicleId = id, title = "t", dueDate = "2027-01-01", dueMileage = 0))
        }

        dao.deleteVehicleWithRecords(dao.getVehicleById(dropId)!!)

        assertEquals(listOf(keepId), dao.getAllVehicles().first().map { it.id })
        assertEquals(setOf(keepId), dao.getAllFuelRecords().first().map { it.vehicleId }.toSet())
        assertEquals(setOf(keepId), dao.getAllMaintenanceRecords().first().map { it.vehicleId }.toSet())
        assertEquals(setOf(keepId), dao.getAllReminders().first().map { it.vehicleId }.toSet())
    }
}
