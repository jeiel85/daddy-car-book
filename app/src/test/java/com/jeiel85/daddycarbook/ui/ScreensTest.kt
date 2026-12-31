package com.jeiel85.daddycarbook.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Fuel
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.data.Settings
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.TableImport
import com.jeiel85.daddycarbook.ui.screens.*
import com.jeiel85.daddycarbook.ui.theme.CarTheme
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.ImportState
import com.jeiel85.daddycarbook.viewmodel.LedgerActions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy

/** 모든 화면을 app/build/screens에 그린다. 그리다 멈추면 시험이 깨지고, 모양은 그림으로 본다. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ScreensTest(private val shot: Shot) {
    @get:Rule val rule = createComposeRule()

    class Shot(val name: String, val device: String = PHONE, val dark: Boolean = false, val font: Float = 1f, val tab: Tab? = null, val content: @Composable () -> Unit) {
        override fun toString() = name
    }

    @Test
    fun draw() {
        RuntimeEnvironment.setQualifiers(shot.device)
        RuntimeEnvironment.setFontScale(shot.font)
        rule.setContent {
            CarTheme(shot.dark) {
                CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink) {
                    Column(Modifier.fillMaxSize().background(LocalInk.current.paper)) {
                        Box(Modifier.weight(1f)) {
                            shot.content()
                            if (shot.tab == Tab.LEDGER && shot.name != "05-first-run") Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { AddButton(go) }
                        }
                        shot.tab?.let { Tabs(it) {} }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/screens/${shot.name}.png")
    }

    companion object {
        private const val PHONE = "ko-rKR-w392dp-h780dp-port-notnight-420dpi"
        private const val SMALL = "ko-rKR-w340dp-h680dp-port-notnight-320dpi"
        private const val TABLET = "ko-rKR-w900dp-h1280dp-port-notnight-240dpi"
        private const val TODAY = "2026-12-31"

        private val go = Navigator(null)
        private val actions = Proxy.newProxyInstance(LedgerActions::class.java.classLoader, arrayOf(LedgerActions::class.java)) { _, _, _ -> null } as LedgerActions

        private val entries = buildList {
            var id = 0L
            var km = 38_120
            // 열흘에서 보름마다 넣는 평범한 한 해. 마지막 한 번은 덜 채웠다.
            val fills = listOf(41.2, 38.9, 43.5, 40.1, 39.4, 42.8, 37.6, 41.9, 40.7, 38.2, 43.1, 39.9, 41.4, 40.3, 38.8, 42.2, 20.0)
            val rates = listOf(12.1, 11.4, 12.6, 13.2, 13.0, 13.8, 13.5, 12.9, 12.2, 12.8, 13.4, 13.7, 13.1, 12.4, 11.8, 11.5, 11.9)
            val places = listOf("한마음주유소", "GS칼텍스 행복셀프", "한마음주유소")
            fills.forEachIndexed { i, liters ->
                km += (liters * rates[i]).toInt()
                val date = Days.plus("2026-02-03", i * 20)
                add(Entry(++id, 1, EntryKind.FUEL, date, km, Math.round(liters * (1_598 + i * 6)), liters, full = i != 16, place = places[i % 3]))
            }
            add(Entry(++id, 1, EntryKind.SERVICE, "2026-02-14", 39_000, 92_000, items = "엔진오일\n에어컨 필터", place = "블루핸즈 강서점"))
            add(Entry(++id, 1, EntryKind.SERVICE, "2025-11-20", 36_900, 40_000, items = "타이어 위치 교환", place = "타이어뱅크"))
            add(Entry(++id, 1, EntryKind.SERVICE, "2026-12-19", 47_050, 28_000, items = "와이퍼", place = "이마트", memo = "운전석만 700mm"))
            add(Entry(++id, 1, EntryKind.COST, "2026-03-09", null, 684_000, items = "보험"))
            add(Entry(++id, 1, EntryKind.COST, "2026-12-26", null, 12_000, items = "세차", place = "워시존"))
            add(Entry(++id, 1, EntryKind.COST, "2026-12-29", null, 4_800, items = "통행료"))
            add(Entry(++id, 1, EntryKind.ODO, "2026-12-30", 47_420))
            add(Entry(++id, 2, EntryKind.FUEL, "2026-12-11", 8_200, 19_400, 55.9, place = "이브이시스 시청"))
        }
        private val book = Book(
            Ledger(
                listOf(Car(1, "아반떼", "12가 3456", "현대", "아반떼 CN7", 2022), Car(2, "아내 차", "123나 4567", "기아", "EV3", 2025, Fuel.EV)),
                entries,
                listOf(
                    Care(1, 1, "엔진오일", everyKm = 10_000, everyMonths = 12), Care(2, 1, "에어컨 필터", everyKm = 15_000, everyMonths = 12), Care(3, 1, "타이어 위치 교환", everyKm = 10_000, everyMonths = 12),
                    Care(4, 1, "와이퍼", everyMonths = 12), Care(5, 1, "브레이크액", everyKm = 50_000), Care(6, 1, Cares.INSURANCE, true, null, 12, "2027-03-10"), Care(7, 1, Cares.INSPECTION, true, null, 24, "2027-01-18"),
                    Care(8, 1, "블랙박스 보증 끝", true, dueDate = "2026-10-01", isDone = true),
                ),
            ),
            TODAY,
        )
        private val car = book.cars[0]
        private val ev = book.cars[1]
        private val empty = Book(Ledger(), TODAY)
        private val fresh = Book(Ledger(listOf(Car(1, "아반떼")), emptyList(), Cares.starters(Fuel.GASOLINE).mapIndexed { i, c -> c.copy(id = i + 1L, carId = 1) }), TODAY)
        private val settings = Settings(carId = 1, backupUri = "x", backupName = "차계부 백업.json", lastBackupAt = 1798677000000)
        private val pickers = FilePickers({}, {}, {}, { _, _ -> })
        private const val SMS = "[Web발신]\n신한카드(1234)승인 홍*동 65,000원(일시불)12/28 18:32 한마음주유소 누적1,234,567원"
        private const val TABLE = "날짜,주행거리(km),주유금액,주유량,주유소\n2025.5.20,31200,62000,38.5,한마음주유소\n2025.6.4,31710,58000,36.1,행복셀프\n언젠가,32000,50000,30,"

        private fun ledger(b: Book) = @Composable { LedgerScreen(b, b.cars.firstOrNull(), actions, go) {} }
        private fun entry(id: Long = 0, kind: EntryKind = EntryKind.FUEL, care: Long = 0, shared: String = "") = @Composable { EntryScreen(book, car, actions, go, id, kind, care, shared) }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots() = listOf(
            Shot("01-ledger", tab = Tab.LEDGER, content = ledger(book)),
            Shot("02-ledger-dark", dark = true, tab = Tab.LEDGER, content = ledger(book)),
            Shot("03-ledger-big-font", SMALL, font = 1.6f, tab = Tab.LEDGER, content = ledger(book)),
            Shot("04-ledger-tablet", TABLET, tab = Tab.LEDGER, content = ledger(book)),
            Shot("05-first-run", tab = Tab.LEDGER, content = ledger(empty)),
            Shot("06-ledger-fresh", tab = Tab.LEDGER, content = ledger(fresh)),
            Shot("07-ledger-ev", tab = Tab.LEDGER) { LedgerScreen(book, ev, actions, go) {} },
            Shot("08-fuel-new", content = entry()),
            Shot("09-fuel-edit-dark", dark = true, content = entry(id = 5)),
            Shot("10-fuel-big-font", SMALL, font = 1.6f, content = entry()),
            Shot("11-fuel-shared", content = entry(shared = SMS)),
            Shot("12-service", content = entry(kind = EntryKind.SERVICE, care = 1)),
            Shot("13-cost", content = entry(kind = EntryKind.COST)),
            Shot("14-odometer", content = entry(kind = EntryKind.ODO)),
            Shot("15-cares", tab = Tab.CARES) { CaresScreen(book, car, actions, go) },
            Shot("16-cares-dark", dark = true, tab = Tab.CARES) { CaresScreen(book, car, actions, go) },
            Shot("17-cares-big-font", SMALL, font = 1.6f, tab = Tab.CARES) { CaresScreen(book, car, actions, go) },
            Shot("18-care-new") { CareEditScreen(fresh, fresh.cars[0], actions, go, 0) },
            Shot("19-care-edit") { CareEditScreen(book, car, actions, go, 1) },
            Shot("20-care-fixed") { CareEditScreen(book, car, actions, go, 6) },
            Shot("21-stats", "ko-rKR-w392dp-h1250dp-port-notnight-420dpi", tab = Tab.STATS) { StatsScreen(book, car, actions, go) },
            Shot("22-stats-dark", dark = true, tab = Tab.STATS) { StatsScreen(book, car, actions, go) },
            Shot("23-stats-big-font", SMALL, font = 1.6f, tab = Tab.STATS) { StatsScreen(book, car, actions, go) },
            Shot("24-car-new") { CarEditScreen(empty, actions, go, 0) },
            Shot("25-car-edit") { CarEditScreen(book, actions, go, 2) },
            Shot("26-more", tab = Tab.MORE) { MoreScreen(book, settings, actions, go, pickers, true) },
            Shot("27-more-big-font", SMALL, font = 1.6f, tab = Tab.MORE) { MoreScreen(book, Settings(), actions, go, pickers, false) },
            Shot("28-import-start") { ImportScreen(null, car, actions, go) {} },
            Shot("29-import-preview") { ImportScreen(ImportState("주유 기록.csv", TableImport.read(TABLE.toByteArray(), TODAY)), car, actions, go) {} },
        )
    }
}
