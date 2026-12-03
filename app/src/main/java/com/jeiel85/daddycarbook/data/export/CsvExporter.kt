package com.jeiel85.daddycarbook.data.export

import com.jeiel85.daddycarbook.data.model.FuelRecord
import com.jeiel85.daddycarbook.data.model.MaintenanceRecord
import com.jeiel85.daddycarbook.data.model.Vehicle

/**
 * 차량·정비·주유 기록을 CSV 문자열로 만든다(Android 의존 없음 → JVM 단위 테스트 가능).
 *
 * - 각 칸은 RFC 4180 규칙으로 감싼다: 쉼표·큰따옴표·줄바꿈이 있으면 큰따옴표로 묶고 안의 `"`는 `""`로 바꾼다.
 *   (예전 구현은 차량명·번호판의 쉼표를 그대로 넣어 열이 밀렸고, 메모의 쉼표·줄바꿈은 공백으로 바꿔 원문을 잃었다.)
 * - 파일 인코딩은 [CSV_CHARSET](UTF-8)과 [UTF8_BOM]을 함께 쓴다. EUC-KR은 이모지·일부 한자를 `?`로 바꿔 데이터를 잃는다.
 */
object CsvExporter {

    /** 엑셀이 UTF-8 CSV를 한글 깨짐 없이 열도록 파일 맨 앞에 붙이는 BOM. */
    const val UTF8_BOM = "﻿"
    val CSV_CHARSET = Charsets.UTF_8

    fun escape(field: String): String {
        val needsQuote = field.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + field.replace("\"", "\"\"") + "\"" else field
    }

    private fun StringBuilder.row(vararg fields: Any) {
        append(fields.joinToString(",") { escape(it.toString()) })
        append('\n')
    }

    fun build(
        vehicles: List<Vehicle>,
        maintenance: List<MaintenanceRecord>,
        fuel: List<FuelRecord>
    ): String {
        val sb = StringBuilder()

        sb.append("=== 차량 목록 ===\n")
        sb.row("ID", "차량명", "등록번호", "제조사", "모델명", "연식", "현재주행거리(km)", "보험만기일", "검사만기일")
        for (v in vehicles) {
            sb.row(v.id, v.name, v.plateNumber, v.manufacturer, v.model, v.year, v.currentMileage, v.insuranceExpireDate, v.inspectionExpireDate)
        }
        sb.append("\n\n")

        sb.append("=== 정비 기록 목록 ===\n")
        sb.row("ID", "차량ID", "정비종류", "정비일자", "수행시주행거리(km)", "비용(원)", "다음교체기한", "다음교체주행거리(km)", "메모")
        for (m in maintenance) {
            sb.row(m.id, m.vehicleId, m.type, m.date, m.mileage, m.cost, m.nextDueDate, m.nextDueMileage, m.memo)
        }
        sb.append("\n\n")

        sb.append("=== 주유 기록 목록 ===\n")
        sb.row("ID", "차량ID", "주유일자", "주유소금액(원)", "리터(L)", "주행거리(km)", "메모")
        for (f in fuel) {
            sb.row(f.id, f.vehicleId, f.date, f.amount, f.liters, f.mileage, f.memo)
        }

        return sb.toString()
    }
}
