package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Fuel
import com.jeiel85.daddycarbook.data.Ledger
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupFormatException(message: String) : Exception(message)

/** 장부 전체를 담는 백업 파일. 읽을 때 앞뒤가 맞는지 확인해, 깨진 파일로 장부를 덮어쓰지 않게 한다. */
object BackupJson {
    private const val APP = "daddycarbook"
    private const val VERSION = 1

    fun write(ledger: Ledger, exportedAt: Long): String = JSONObject()
        .put("app", APP).put("version", VERSION).put("exportedAt", exportedAt)
        .put("cars", ledger.cars.toJson {
            put("id", it.id).put("name", it.name).put("plate", it.plate).put("maker", it.maker).put("model", it.model)
                .put("year", it.year).put("fuel", it.fuel.name).put("createdAt", it.createdAt)
        })
        .put("entries", ledger.entries.toJson {
            put("id", it.id).put("carId", it.carId).put("kind", it.kind.name).put("date", it.date).put("odometer", it.odometer ?: JSONObject.NULL)
                .put("amount", it.amount).put("volume", it.volume ?: JSONObject.NULL).put("full", it.full).put("missed", it.missed)
                .put("items", it.items).put("place", it.place).put("memo", it.memo)
        })
        .put("cares", ledger.cares.toJson {
            put("id", it.id).put("carId", it.carId).put("name", it.name).put("fixed", it.fixed).put("everyKm", it.everyKm ?: JSONObject.NULL)
                .put("everyMonths", it.everyMonths ?: JSONObject.NULL).put("dueDate", it.dueDate).put("dueKm", it.dueKm ?: JSONObject.NULL).put("isDone", it.isDone)
        })
        .toString()

    fun read(text: String): Ledger = try {
        val root = JSONObject(text.removePrefix("\uFEFF"))
        if (root.optString("app") != APP) throw BackupFormatException("이 앱에서 만든 백업 파일이 아니에요")
        if (root.getInt("version") > VERSION) throw BackupFormatException("더 새로운 버전에서 만든 백업이에요. 앱을 업데이트해 주세요")
        Ledger(
            root.getJSONArray("cars").map {
                Car(it.getLong("id"), it.getString("name"), it.getString("plate"), it.getString("maker"), it.getString("model"), it.getInt("year"), Fuel.valueOf(it.getString("fuel")), it.getLong("createdAt"))
            },
            root.getJSONArray("entries").map {
                Entry(
                    it.getLong("id"), it.getLong("carId"), EntryKind.valueOf(it.getString("kind")), it.getString("date"), it.intOrNull("odometer"), it.getLong("amount"),
                    if (it.isNull("volume")) null else it.getDouble("volume"), it.getBoolean("full"), it.getBoolean("missed"), it.getString("items"), it.getString("place"), it.getString("memo"),
                )
            },
            root.getJSONArray("cares").map {
                Care(it.getLong("id"), it.getLong("carId"), it.getString("name"), it.getBoolean("fixed"), it.intOrNull("everyKm"), it.intOrNull("everyMonths"), it.getString("dueDate"), it.intOrNull("dueKm"), it.getBoolean("isDone"))
            },
        ).also(::check)
    } catch (e: JSONException) {
        throw BackupFormatException("백업 파일이 깨졌거나 다른 파일이에요")
    } catch (e: IllegalArgumentException) {
        throw BackupFormatException("백업 파일의 내용이 올바르지 않아요")
    }

    private fun check(ledger: Ledger) {
        listOf(ledger.cars.map { it.id }, ledger.entries.map { it.id }, ledger.cares.map { it.id }).forEach { ids -> require(ids.all { it > 0 } && ids.toSet().size == ids.size) }
        val cars = ledger.cars.map { it.id }.toSet()
        require(ledger.entries.all {
            it.carId in cars && DateInput.isValid(it.date) && it.amount >= 0 &&
                (it.odometer ?: 0) >= 0 && (it.volume ?: 1.0).let { v -> v.isFinite() && v > 0 }
        })
        require(ledger.cares.all {
            it.carId in cars && (it.dueDate.isEmpty() || DateInput.isValid(it.dueDate)) && (it.everyKm ?: 1) > 0 && (it.everyMonths ?: 1) > 0
        })
    }

    private fun <T> List<T>.toJson(fill: JSONObject.(T) -> JSONObject): JSONArray = JSONArray().also { array -> forEach { array.put(JSONObject().fill(it)) } }
    private fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = List(length()) { read(getJSONObject(it)) }
    private fun JSONObject.intOrNull(key: String): Int? = if (isNull(key)) null else getInt(key)
}
