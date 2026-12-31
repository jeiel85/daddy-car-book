package com.jeiel85.daddycarbook.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.jeiel85.daddycarbook.R
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.Money
import java.io.ByteArrayOutputStream

/** 차를 팔거나 정비소에 보일 때 쓰는 정비 이력. A4 크기 PDF로 만든다. */
object ServiceReport {
    data class Row(val date: String, val odometer: String, val items: String, val place: String, val amount: String)

    fun rows(book: CarBook, withCost: Boolean): List<Row> = book.entries.filter { it.kind == EntryKind.SERVICE }.reversed().map {
        Row(
            Days.dotted(it.date), it.odometer?.let { km -> "${Money.grouped(km.toLong())}km" } ?: "", it.itemList.joinToString(", ").ifEmpty { "정비" }, it.place,
            if (withCost && it.amount > 0) "${Money.grouped(it.amount)}원" else "",
        )
    }

    fun pdf(context: Context, book: CarBook, withCost: Boolean): ByteArray {
        val doc = PdfDocument()
        draw(context, book, withCost) { number, paint ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
            paint(page.canvas)
            doc.finishPage(page)
        }
        return ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
    }

    /** 쪽마다 [page]를 불러 그린다. 시험은 PDF 대신 그림에 그려 모양을 본다. */
    fun draw(context: Context, book: CarBook, withCost: Boolean, page: (Int, (Canvas) -> Unit) -> Unit) {
        val regular = ResourcesCompat.getFont(context, R.font.sans_regular) ?: Typeface.DEFAULT
        val bold = ResourcesCompat.getFont(context, R.font.sans_bold) ?: Typeface.DEFAULT_BOLD
        fun paint(size: Float, face: Typeface = regular, tone: Int = 0xFF16191D.toInt()) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; color = tone }
        val title = paint(20f, bold)
        val head = paint(9f, bold, 0xFF58606A.toInt())
        val body = paint(10f)
        val strong = paint(10f, bold)
        val small = paint(8.5f, tone = 0xFF58606A.toInt())
        val line = Paint().apply { color = 0xFFD8DDE2.toInt(); strokeWidth = 0.7f }

        val car = book.car
        val rows = rows(book, withCost)
        val columns = if (withCost) floatArrayOf(LEFT, 112f, 178f, 390f, 556f) else floatArrayOf(LEFT, 112f, 178f, 430f, 556f)
        var number = 0
        var index = 0
        do {
            number++
            page(number) { c ->
                var y = 60f
                if (number == 1) {
                    c.drawText("정비 이력", LEFT, y, title)
                    y += 22
                    c.drawText(listOf(car.name, car.plate, listOf(car.maker, car.model).filter { it.isNotBlank() }.joinToString(" "), if (car.year > 0) "${car.year}년식" else "", car.fuel.label).filter { it.isNotBlank() }.distinct().joinToString("  ·  "), LEFT, y, strong)
                    y += 16
                    c.drawText(listOfNotNull(book.reading?.let { "주행거리 ${Money.grouped(it.odometer!!.toLong())}km (${Days.dotted(it.date)})" }, "정비 ${rows.size}건").joinToString("  ·  "), LEFT, y, body)
                    y += 26
                }
                listOf("날짜", "주행거리", "항목", "정비소").forEachIndexed { i, text -> c.drawText(text, columns[i], y, head) }
                if (withCost) c.drawText("금액", RIGHT - head.measureText("금액"), y, head)
                y += 7
                c.drawLine(LEFT, y, RIGHT, y, line)
                while (index < rows.size && y < HEIGHT - 84) {
                    val r = rows[index++]
                    val lines = wrap(r.items, strong, columns[3] - columns[2] - 10)
                    y += 16
                    c.drawText(r.date, columns[0], y, body)
                    c.drawText(r.odometer, columns[1], y, body)
                    c.drawText(TextUtils.ellipsize(r.place, body, (if (withCost) 82f else RIGHT - columns[3]), TextUtils.TruncateAt.END).toString(), columns[3], y, body)
                    if (withCost) c.drawText(r.amount, RIGHT - body.measureText(r.amount), y, body)
                    lines.forEachIndexed { i, text -> c.drawText(text, columns[2], y + i * 13, strong) }
                    y += (lines.size - 1) * 13 + 7
                    c.drawLine(LEFT, y, RIGHT, y, line)
                }
                c.drawText("차주가 직접 적은 기록이며 공식 이력이나 성능 점검표를 대신하지 않습니다. ${Days.dotted(book.today)}에 만듦", LEFT, HEIGHT - 40f, small)
                "$number".let { c.drawText(it, RIGHT - small.measureText(it), HEIGHT - 40f, small) }
            }
        } while (index < rows.size)
    }

    private fun wrap(text: String, paint: TextPaint, width: Float): List<String> {
        val lines = mutableListOf<String>()
        var rest = text
        while (rest.isNotEmpty() && lines.size < 6) {
            val n = paint.breakText(rest, true, width, null).coerceAtLeast(1)
            // 쉼표 뒤에서 끊을 수 있으면 거기서 끊는다.
            val cut = if (n >= rest.length) n else (rest.lastIndexOf(", ", n).takeIf { it > 0 }?.plus(2) ?: n)
            lines += rest.take(cut).trimEnd()
            rest = rest.drop(cut)
        }
        return lines
    }

    const val WIDTH = 595
    const val HEIGHT = 842
    private const val LEFT = 40f
    private const val RIGHT = 556f
}
