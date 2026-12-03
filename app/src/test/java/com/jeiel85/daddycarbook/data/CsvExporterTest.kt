package com.jeiel85.daddycarbook.data

import com.jeiel85.daddycarbook.data.export.CsvExporter
import com.jeiel85.daddycarbook.data.model.FuelRecord
import com.jeiel85.daddycarbook.data.model.MaintenanceRecord
import com.jeiel85.daddycarbook.data.model.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {

    @Test
    fun escape_quotesFieldsWithCommaQuoteOrNewline() {
        assertEquals("plain", CsvExporter.escape("plain"))
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", CsvExporter.escape("line1\nline2"))
    }

    @Test
    fun build_keepsCommasInVehicleNameAndMemoWithoutShiftingColumns() {
        val vehicle = Vehicle(
            id = 1, name = "아빠차, 쏘렌토", plateNumber = "12가 3456", manufacturer = "기아",
            model = "쏘렌토", year = 2022, currentMileage = 42000,
            insuranceExpireDate = "2027-01-01", inspectionExpireDate = "2027-06-01", createdAt = 0
        )
        val maintenance = MaintenanceRecord(
            id = 7, vehicleId = 1, type = "엔진오일", date = "2026-12-01", mileage = 42000,
            cost = 75000, memo = "필터 포함, \"순정\"\n다음엔 합성유", nextDueDate = "2027-06-01", nextDueMileage = 52000
        )
        val fuel = FuelRecord(
            id = 3, vehicleId = 1, date = "2026-12-02", amount = 50000, liters = 32.5,
            mileage = 42100, memo = "SK, 강남 🚗"
        )

        val csv = CsvExporter.build(listOf(vehicle), listOf(maintenance), listOf(fuel))

        assertTrue(csv.contains("1,\"아빠차, 쏘렌토\",12가 3456,기아,쏘렌토,2022,42000,2027-01-01,2027-06-01\n"))
        assertTrue(csv.contains("7,1,엔진오일,2026-12-01,42000,75000,2027-06-01,52000,\"필터 포함, \"\"순정\"\"\n다음엔 합성유\"\n"))
        assertTrue(csv.contains("3,1,2026-12-02,50000,32.5,42100,\"SK, 강남 🚗\"\n"))
    }

    @Test
    fun charset_canRepresentCharactersEucKrWouldLose() {
        val text = "SK, 강남 🚗"
        val roundTrip = String(text.toByteArray(CsvExporter.CSV_CHARSET), CsvExporter.CSV_CHARSET)
        assertEquals(text, roundTrip)
    }
}
