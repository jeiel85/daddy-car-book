package com.jeiel85.daddycarbook.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** [unit]은 연료를 재는 단위, [verb]는 넣는 일을 부르는 말. */
enum class Fuel(val label: String, val unit: String, val verb: String) {
    GASOLINE("휘발유", "L", "주유"), DIESEL("경유", "L", "주유"), LPG("LPG", "L", "충전"), EV("전기", "kWh", "충전")
}

@Entity(tableName = "cars")
data class Car(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val plate: String = "",
    val maker: String = "",
    val model: String = "",
    /** 모르면 0. */
    val year: Int = 0,
    val fuel: Fuel = Fuel.GASOLINE,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class EntryKind(val label: String) { FUEL("주유"), SERVICE("정비"), COST("지출"), ODO("주행거리") }

/** 장부의 한 줄. 주유·정비·지출·주행거리 확인을 한 표에 두어 주행거리의 흐름을 하나로 본다. */
@Entity(
    tableName = "entries",
    foreignKeys = [ForeignKey(Car::class, ["id"], ["carId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("carId")],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val carId: Long,
    val kind: EntryKind,
    /** YYYY-MM-DD */
    val date: String,
    /** 계기판의 누적 주행거리(km). 모르면 null. */
    val odometer: Int? = null,
    val amount: Long = 0,
    /** 넣은 양. 단위는 차의 [Fuel.unit]. 모르면 null. */
    val volume: Double? = null,
    /** 가득 채웠는지. 연비는 가득 채운 두 번 사이로만 센다. */
    val full: Boolean = true,
    /** 이 주유 바로 앞에 적지 못한 주유가 있었는지. */
    val missed: Boolean = false,
    /** 정비 항목들 또는 지출 종류. 한 줄에 하나씩. */
    val items: String = "",
    val place: String = "",
    val memo: String = "",
) {
    val itemList: List<String> get() = items.split('\n').filter { it.isNotBlank() }
}

/**
 * 챙길 일. 두 가지가 있다.
 * - 교체 주기([fixed]=false): 마지막으로 바꾼 정비 기록에서 [everyKm]·[everyMonths] 중 먼저 오는 때.
 * - 정한 날([fixed]=true): [dueDate]·[dueKm]. [everyMonths]가 있으면 끝낼 때마다 그만큼 뒤로 넘긴다(보험, 검사).
 */
@Entity(
    tableName = "cares",
    foreignKeys = [ForeignKey(Car::class, ["id"], ["carId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("carId")],
)
data class Care(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val carId: Long,
    val name: String,
    val fixed: Boolean = false,
    val everyKm: Int? = null,
    val everyMonths: Int? = null,
    val dueDate: String = "",
    val dueKm: Int? = null,
    val isDone: Boolean = false,
)

data class Ledger(val cars: List<Car> = emptyList(), val entries: List<Entry> = emptyList(), val cares: List<Care> = emptyList()) {
    val isEmpty: Boolean get() = cars.isEmpty()
}
