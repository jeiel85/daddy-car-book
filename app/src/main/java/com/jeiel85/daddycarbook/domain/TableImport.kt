package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.util.InputParsing

/** [car]가 비어 있으면 지금 보고 있는 차에 넣는다. */
data class ImportRow(val entry: Entry, val car: String = "")
data class SkippedRow(val line: Int, val reason: String)
data class ImportPreview(val rows: List<ImportRow>, val skipped: List<SkippedRow>)

/** 다른 앱이나 직접 만든 표를 읽는다. 제목 줄의 이름으로 칸을 알아보고, 한 파일에 표가 여럿이면 차례로 읽는다. */
object TableImport {
    private enum class Column(vararg val names: String) {
        DATE("날짜", "일자", "일시", "주유일", "주유일자", "정비일", "정비일자", "date"),
        ODO("주행거리", "누적주행거리", "총주행거리", "계기판", "적산거리", "수행시주행거리", "odometer", "odo", "mileage"),
        AMOUNT("금액", "비용", "총액", "총금액", "주유금액", "주유비", "정비비", "결제금액", "지출", "주유소금액", "cost", "totalcost", "amount", "total"),
        VOLUME("주유량", "충전량", "리터", "주유리터", "용량", "volume", "liters", "litres", "quantity"),
        PRICE("단가", "유가", "리터당가격", "리터당단가", "unitprice", "price/l"),
        KIND("구분", "종류", "유형", "분류", "type", "category"),
        ITEM("항목", "정비항목", "정비종류", "정비내용", "내용", "내역", "service", "item", "title"),
        PLACE("장소", "주유소", "정비소", "업체", "가맹점", "상호", "station", "place", "location"),
        MEMO("메모", "비고", "참고", "notes", "note", "memo"),
        FULL("가득", "가득주유", "만땅", "완충", "full", "fulltank"),
        MISSED("빠진주유", "누락", "missed"),
        CAR("차량명", "차량", "차", "vehicle", "car"),
        CAR_ID("차량id"),
    }

    private val UNIT = Regex("""\s*(km|l|ℓ|리터|kwh|원)$""", RegexOption.IGNORE_CASE)

    /** 엑셀이 정수에 붙이는 ".0". */
    private val WHOLE = Regex("""\.0+$""")
    private val YES = setOf("예", "네", "o", "y", "yes", "true", "1", "가득", "완충", "만땅", "v")
    private val FUEL_WORDS = listOf("주유", "충전", "휘발유", "경유", "fuel", "refuel", "gas")
    private val SERVICE_WORDS = listOf("정비", "교환", "교체", "수리", "점검", "소모품", "service", "maintenance", "repair")

    fun read(bytes: ByteArray, today: String): ImportPreview {
        val tables = if (Xlsx.isXlsx(bytes)) Xlsx.sheets(bytes) else listOf(Csv.parse(Csv.decode(bytes)))
        val rows = mutableListOf<ImportRow>()
        val skipped = mutableListOf<SkippedRow>()
        var found = false
        tables.forEach { if (read(it, today, rows, skipped)) found = true }
        if (!found) throw BackupFormatException("'날짜'와 '금액'이나 '주행거리' 제목이 있는 줄을 찾지 못했어요")
        return ImportPreview(rows, skipped)
    }

    private fun key(cell: String) = cell.replace(Regex("""\(.*?\)|\s"""), "").lowercase()

    private fun header(row: List<String>): Map<Column, Int>? {
        val found = mutableMapOf<Column, Int>()
        row.forEachIndexed { index, cell -> Column.entries.firstOrNull { key(cell) in it.names }?.let { found.putIfAbsent(it, index) } }
        return found.takeIf { Column.DATE in it && (Column.AMOUNT in it || Column.ODO in it || Column.VOLUME in it) }
    }

    private fun read(table: List<List<String>>, today: String, rows: MutableList<ImportRow>, skipped: MutableList<SkippedRow>): Boolean {
        var columns: Map<Column, Int>? = null
        var carList: Pair<Int, Int>? = null
        val carNames = mutableMapOf<String, String>()
        table.forEachIndexed { index, row ->
            header(row)?.let { columns = it; carList = null; return@forEachIndexed }
            val keys = row.map(::key)
            // 1.0이 내보낸 파일은 차 목록이 먼저 나오고, 기록에는 차 번호만 있다.
            if ("id" in keys && "차량명" in keys) { carList = keys.indexOf("id") to keys.indexOf("차량명"); columns = null; return@forEachIndexed }
            carList?.let { (id, name) -> if (row.size > maxOf(id, name) && row[id].isNotBlank()) carNames[row[id]] = row[name] }
            val at = columns ?: return@forEachIndexed
            if (row.count { it.isNotBlank() } < 2) return@forEachIndexed
            fun cell(column: Column): String =
                at[column]?.let { row.getOrNull(it) }.orEmpty().let { if (it.length > 1 && it[0] == '\'' && it[1] in "=+-@") it.drop(1) else it }
            // 주유량 칸이 있고 구분과 항목이 없으면 주유만 적은 표다. 양을 비운 줄도 주유로 두어야 연비 구간이 끊긴다.
            val fuelOnly = Column.VOLUME in at && Column.KIND !in at && Column.ITEM !in at
            when (val result = entry(::cell, today, fuelOnly)) {
                is String -> skipped += SkippedRow(index + 1, result)
                is Entry -> rows += ImportRow(result, cell(Column.CAR).ifBlank { carNames[cell(Column.CAR_ID)].orEmpty() })
            }
        }
        return columns != null || rows.isNotEmpty()
    }

    /** 읽은 기록이나, 읽지 못한 까닭. */
    private fun entry(cell: (Column) -> String, today: String, fuelOnly: Boolean): Any {
        val rawDate = cell(Column.DATE)
        val date = date(rawDate, today) ?: return if (rawDate.isBlank()) "날짜가 없음" else "날짜를 읽지 못함: $rawDate"
        val rawOdo = number(cell(Column.ODO))
        val odometer = if (rawOdo.isEmpty()) null else InputParsing.parseMileage(rawOdo.replace(WHOLE, "")) ?: return "주행거리를 읽지 못함: ${cell(Column.ODO)}"
        if ((odometer ?: 0) !in 0..Odometer.MAX) return "주행거리가 너무 큼: ${cell(Column.ODO)}"
        val rawVolume = number(cell(Column.VOLUME))
        val volume = if (rawVolume.isEmpty()) null else InputParsing.parseLiters(rawVolume) ?: return "주유량을 읽지 못함: ${cell(Column.VOLUME)}"
        val price = InputParsing.parseAmount(number(cell(Column.PRICE)).replace(WHOLE, ""))
        val rawAmount = cell(Column.AMOUNT)
        val amount = when {
            rawAmount.isNotBlank() -> AmountInput.parseLoose(rawAmount) ?: return "금액을 읽지 못함: $rawAmount"
            volume != null && price != null -> Math.round(volume * price)
            else -> 0
        }
        val kindText = cell(Column.KIND)
        val item = cell(Column.ITEM)
        val words = "$kindText $item".lowercase()
        val kind = when {
            EntryKind.entries.any { it.label == kindText } -> EntryKind.entries.first { it.label == kindText }
            fuelOnly || (volume ?: 0.0) > 0 || FUEL_WORDS.any { it in kindText.lowercase() } -> EntryKind.FUEL
            SERVICE_WORDS.any { it in words } || Cares.TEMPLATES.any { it.name in item || it.name in kindText } -> EntryKind.SERVICE
            amount == 0L && item.isBlank() && odometer != null -> EntryKind.ODO
            item.isNotBlank() && kindText.isBlank() && COST_CATEGORIES.none { it in item } -> EntryKind.SERVICE
            else -> EntryKind.COST
        }
        val full = cell(Column.FULL)
        return Entry(
            carId = 0, kind = kind, date = date, odometer = odometer?.takeIf { it > 0 }, amount = amount,
            volume = volume?.takeIf { it > 0 && kind == EntryKind.FUEL },
            full = full.isBlank() || full.lowercase() in YES, missed = cell(Column.MISSED).lowercase() in YES,
            items = when (kind) {
                EntryKind.SERVICE -> item.ifBlank { kindText }.split(" / ", ",", "·", "+").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                EntryKind.COST -> item.ifBlank { kindText.takeIf { it != EntryKind.COST.label }.orEmpty() }.ifBlank { "기타" }
                else -> ""
            },
            place = cell(Column.PLACE), memo = cell(Column.MEMO),
        )
    }

    private fun number(raw: String) = raw.trim().replace(UNIT, "")

    private fun date(raw: String, today: String): String? {
        // 엑셀은 날짜를 1899-12-30부터 센 날수로 저장한다. 1954년~2119년 사이만 날짜로 본다.
        raw.toDoubleOrNull()?.toInt()?.takeIf { it in 20_000..80_000 }?.let { return Days.plus("1899-12-30", it) }
        return DateInput.parseLoose(raw, today)
    }
}
