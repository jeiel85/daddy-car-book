package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Ledger
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

object Csv {
    /** 엑셀(한국어 Windows)이 UTF-8로 읽도록 파일 맨 앞에 붙인다. */
    const val BOM = "\uFEFF"

    val HEADER = listOf("날짜", "차량명", "구분", "항목", "주행거리(km)", "금액(원)", "주유량", "단가", "가득", "빠진 주유", "장소", "메모")

    fun write(ledger: Ledger): String {
        val cars = ledger.cars.associateBy { it.id }
        val rows = ledger.entries.sortedWith(FuelMath.ORDER).map { e ->
            val fuel = e.kind == EntryKind.FUEL
            listOf(
                e.date, cars[e.carId]?.name.orEmpty(), e.kind.label, e.itemList.joinToString(" / "), e.odometer?.toString().orEmpty(), e.amount.toString(),
                e.volume?.let(FuelMath::volume).orEmpty(), if (fuel && e.volume != null && e.amount > 0) Math.round(e.amount / e.volume).toString() else "",
                if (fuel) (if (e.full) "예" else "아니요") else "", if (e.missed) "예" else "", e.place, e.memo,
            )
        }
        return BOM + (listOf(HEADER) + rows).joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",", transform = ::quote) }
    }

    /** 쉼표·따옴표·줄바꿈은 RFC 4180대로 감싼다. 엑셀이 수식으로 실행할 수 있는 글자로 시작하면 앞에 '를 붙인다. */
    fun quote(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value
        return if (safe.any { it in ",\"\r\n" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    fun parse(text: String): List<List<String>> {
        val body = text.removePrefix(BOM)
        val separator = listOf(',', '\t', ';').maxBy { s -> body.lineSequence().take(20).sumOf { line -> line.count { it == s } } }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() { row.add(cell.toString().trim()); cell.clear() }
        fun endRow() { endCell(); rows.add(row); row = mutableListOf() }
        while (i < body.length) {
            val c = body[i]
            when {
                quoted && c == '"' && body.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' && cell.isBlank() -> { cell.clear(); quoted = true }
                c == separator -> endCell()
                c == '\n' -> endRow()
                c != '\r' -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    /** 한국어 엑셀이 만든 CSV는 UTF-8이 아니라 CP949인 경우가 많다. */
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return String(bytes, Charsets.UTF_16LE).removePrefix(BOM)
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return String(bytes, Charsets.UTF_16BE).removePrefix(BOM)
        }
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            val korean = listOf("x-windows-949", "MS949", "EUC-KR").first { runCatching { Charset.isSupported(it) }.getOrDefault(false) }
            String(bytes, Charset.forName(korean))
        }
    }
}
