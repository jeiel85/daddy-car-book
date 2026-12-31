package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.util.InputParsing

class OldVehicle(val id: Long, val name: String, val plate: String, val maker: String, val model: String, val year: Int, val mileage: Int, val insurance: String, val inspection: String, val createdAt: Long)
class OldService(val vehicleId: Long, val type: String, val date: String, val mileage: Int, val cost: Long, val memo: String, val nextDate: String, val nextMileage: Int)
class OldFuel(val vehicleId: Long, val date: String, val amount: Long, val liters: Double, val mileage: Int, val memo: String)
class OldReminder(val vehicleId: Long, val title: String, val date: String, val mileage: Int, val isDone: Boolean)

/**
 * 1.0의 장부. 새 장부로 바꿀 때 지키는 것:
 * - 주유와 정비 기록은 하나도 빠뜨리지 않는다. 0으로 적힌 주행거리와 양은 '모름'으로 본다.
 * - 차에 적힌 주행거리가 기록보다 크면 '주행거리' 한 줄로 남긴다.
 * - 정비에 적어 둔 '다음 교체'는 가장 최근 기록의 간격으로 교체 주기를 만든다.
 * - 보험·검사 만기일은 해마다·2년마다 돌아오는 일로 옮긴다. 앱이 저절로 만들었던 같은 내용의 알림은 겹치므로 뺀다.
 */
class OldBook(private val vehicles: List<OldVehicle>, private val services: List<OldService>, private val fuels: List<OldFuel>, private val reminders: List<OldReminder>) {
    fun convert(): Ledger {
        val known = vehicles.map { it.id }.toSet()
        val lost = (services.map { it.vehicleId } + fuels.map { it.vehicleId } + reminders.map { it.vehicleId }).toSet() - known
        val cars = vehicles.map { Car(it.id, it.name, it.plate, it.maker, it.model, it.year, createdAt = it.createdAt) } +
            lost.map { Car(it, "이름 없는 차", createdAt = 0) }
        val born = cars.associate { it.id to Days.ofMillis(it.createdAt) }
        fun date(raw: String, carId: Long) = InputParsing.normalizeIsoDate(raw) ?: born.getValue(carId)

        val entries = services.map {
            Entry(carId = it.vehicleId, kind = EntryKind.SERVICE, date = date(it.date, it.vehicleId), odometer = it.mileage.orNull(), amount = it.cost, items = it.type.trim(), memo = it.memo)
        } + fuels.map {
            Entry(carId = it.vehicleId, kind = EntryKind.FUEL, date = date(it.date, it.vehicleId), odometer = it.mileage.orNull(), amount = it.amount, volume = it.liters.takeIf { l -> l > 0 }, memo = it.memo)
        }
        val readings = vehicles.mapNotNull { v ->
            val mine = entries.filter { it.carId == v.id }
            if (v.mileage <= (mine.maxOfOrNull { it.odometer ?: 0 } ?: 0)) null
            else Entry(carId = v.id, kind = EntryKind.ODO, date = maxOf(born.getValue(v.id), mine.maxOfOrNull { it.date }.orEmpty()), odometer = v.mileage)
        }
        val cycles = services.groupBy { it.vehicleId to it.type.trim() }.mapNotNull { (key, all) ->
            val last = all.maxBy { date(it.date, it.vehicleId) }
            val months = InputParsing.normalizeIsoDate(last.nextDate)?.let { Days.monthsBetween(date(last.date, last.vehicleId), it) }?.takeIf { it > 0 }
            val km = (last.nextMileage - last.mileage).takeIf { last.nextMileage > 0 && it > 0 }
            if (months == null && km == null) null else Care(carId = key.first, name = key.second, everyKm = km, everyMonths = months)
        }
        val dated = vehicles.flatMap { v ->
            listOfNotNull(
                InputParsing.normalizeIsoDate(v.insurance)?.let { Care(carId = v.id, name = Cares.INSURANCE, fixed = true, everyMonths = 12, dueDate = it) },
                InputParsing.normalizeIsoDate(v.inspection)?.let { Care(carId = v.id, name = Cares.INSPECTION, fixed = true, everyMonths = 24, dueDate = it) },
            )
        }
        val made = (cycles + dated).map { it.carId to it.name }.toSet()
        val kept = reminders.filterNot { r ->
            val same = when (r.title) {
                "자동차 보험 갱신 (만기 2주 전)" -> Cares.INSURANCE
                "정기 자동차 검사 준비" -> Cares.INSPECTION
                "엔진오일 상태 점검/교체 주기" -> "엔진오일"
                else -> r.title.removeSuffix(" 교체 알람").takeIf { it != r.title }
            }
            same != null && (r.vehicleId to same) in made
        }.map {
            Care(carId = it.vehicleId, name = it.title, fixed = true, dueDate = InputParsing.normalizeIsoDate(it.date).orEmpty(), dueKm = it.mileage.orNull(), isDone = it.isDone)
        }
        return Ledger(cars, entries + readings, cycles + dated + kept)
    }

    private fun Int.orNull() = takeIf { it > 0 }
}
