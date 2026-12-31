package com.jeiel85.daddycarbook.report

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.jeiel85.daddycarbook.R
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.data.Settings
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.widget.CarWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 앱 밖으로 나가는 것들: 정비 이력 PDF와 홈 화면 위젯. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ko-rKR-w392dp-h820dp-420dpi")
class OutsideTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val ledger = Ledger(
        listOf(Car(1, "아반떼", "12가 3456", "현대", "아반떼 CN7", 2022)),
        (1..60).map { Entry(it.toLong(), 1, EntryKind.SERVICE, "20${10 + it / 5}-0${1 + it % 9}-11", it * 1_000, 80_000, items = "엔진오일\n에어컨 필터\n브레이크 패드", place = "블루핸즈 강서점", memo = "비밀 메모") } +
            Entry(99, 1, EntryKind.FUEL, "2026-01-01", 1, 1, 1.0),
        listOf(Care(1, 1, "엔진오일", everyKm = 10_000)),
    )

    @Test
    fun reportListsOnlyServicesAndLeavesOutCostsWhenAsked() {
        val book = CarBook(ledger.cars[0], ledger, "2026-12-31")
        assertEquals(60, ServiceReport.rows(book, false).size)
        assertTrue(ServiceReport.rows(book, false).all { it.amount.isEmpty() })
        assertEquals("80,000원", ServiceReport.rows(book, true)[0].amount)
        File("build/screens").mkdirs()
        var pages = 0
        ServiceReport.draw(context, book, true) { number, paint ->
            pages = number
            val image = Bitmap.createBitmap(ServiceReport.WIDTH * 2, ServiceReport.HEIGHT * 2, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
            paint(android.graphics.Canvas(image).apply { scale(2f, 2f) })
            File("build/screens/service-report-$number.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertEquals(3, pages)
    }

    @Test
    fun widgetShowsTheNextThingToDo() {
        val view = CarWidget.views(context, ledger, Settings()).apply(context, FrameLayout(context))
        assertEquals("아반떼", view.findViewById<TextView>(R.id.widget_name).text.toString())
        assertTrue(view.findViewById<TextView>(R.id.widget_care).text.startsWith("엔진오일"))
        val density = context.resources.displayMetrics.density
        val w = (230 * density).toInt()
        val h = (150 * density).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { view.draw(android.graphics.Canvas(it)) }
        File("build/screens").mkdirs()
        File("build/screens/widget.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals("차를 먼저 등록해 주세요", CarWidget.views(context, Ledger(), Settings()).apply(context, FrameLayout(context)).findViewById<TextView>(R.id.widget_care).text.toString())
    }
}
