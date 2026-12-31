package com.jeiel85.daddycarbook.ui

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.jeiel85.daddycarbook.CarApp
import com.jeiel85.daddycarbook.MainActivity
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.domain.Days
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 진짜 앱을 띄워 사람이 하는 순서대로 누르고, 저장된 장부로 확인한다. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-rKR-w392dp-h820dp-port-notnight-420dpi")
class AppFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app: CarApp = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<out ComponentActivity>? = null

    private fun ledger(): Ledger = runBlocking { app.repository.snapshot() }
    private fun shown() = rule.onAllNodes(isRoot()).fetchSemanticsNodes().flatMap { root -> generateSequence(listOf(root)) { level -> level.flatMap { it.children }.takeIf { it.isNotEmpty() } }.flatten() }
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString(" | ")
    private fun wait(what: String, check: () -> Boolean) = try {
        // 화면의 일은 메인 루퍼에서 이어지므로, 장부만 들여다볼 때도 루퍼를 돌려 준다.
        rule.waitUntil(10_000) { rule.waitForIdle(); check() }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("$what 기다리다 멈춤. 화면: ${shown()}", e)
    }
    private fun waitFor(text: String) = wait("'$text'") { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitUntil(check: (Ledger) -> Boolean) = wait("장부가 바뀌기를") { check(ledger()) }
    private fun tap(text: String) = rule.onAllNodesWithText(text).onFirst().performClick()

    @Before fun empty() = runBlocking { app.repository.replaceAll(Ledger()) }
    @After fun close() { scenario?.close() }

    private fun open(intent: Intent = Intent(app, MainActivity::class.java)) { scenario = ActivityScenario.launch<MainActivity>(intent) }

    private fun type(label: String, text: String) = rule.onAllNodes(hasSetTextAction() and hasText(label, substring = true)).onFirst().performScrollTo().performTextInput(text)
    private fun settle() = rule.waitForIdle()

    private fun addCar() = runBlocking { app.repository.addCar(Car(name = "아반떼"), Days.plus(Days.today(), -30), 10_000, listOf(Care(carId = 0, name = "엔진오일", everyKm = 10_000))) }

    @Test
    fun registerFuelTwiceSeeEfficiencyDeleteAndUndo() {
        open()
        waitFor("내 차 등록하기")
        tap("내 차 등록하기")
        waitFor("차 이름")
        tap("등록하기")
        waitFor("차 이름을 적어 주세요")
        assertTrue(ledger().isEmpty)
        type("차 이름", "아반떼")
        type("지금 계기판", "10000")
        tap("등록하기")
        waitUntil { it.cars.size == 1 }
        assertEquals(10_000, ledger().entries.single().odometer)
        assertTrue(ledger().cares.any { it.name == "엔진오일" })

        listOf("10100" to "40", "10600" to "40").forEachIndexed { i, (km, liters) ->
            wait("기록하기 단추") { rule.onAllNodesWithContentDescription("기록하기").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("기록하기").performClick()
            waitFor("계기판 주행거리")
            type("계기판 주행거리", km)
            type("금액", "66000")
            type("주유량", liters)
            tap("저장")
            waitUntil { it.entries.count { e -> e.kind == EntryKind.FUEL } == i + 1 }
            settle()
        }
        val saved = ledger()
        assertEquals(listOf(66_000L, 40.0, true, Days.today()), saved.entries.first { it.odometer == 10_600 }.run { listOf(amount, volume, full, date) })
        // 500km / 40L
        waitFor("이번 연비 12.5km/L")
        waitFor("평균 연비")

        rule.onAllNodesWithText("10,600km", substring = true).onFirst().performScrollTo().performClick()
        waitFor("기록 고치기")
        rule.onNodeWithContentDescription("기록 지우기").performClick()
        waitUntil { it.entries.size == saved.entries.size - 1 }
        waitFor("되돌리기")
        tap("되돌리기")
        waitUntil { it.entries.size == saved.entries.size }
        assertEquals(saved, ledger())
    }

    @Test
    fun aTypoInTheOdometerIsAskedAboutBeforeSaving() {
        addCar()
        open(Intent(app, MainActivity::class.java).setAction(MainActivity.ACTION_ODO))
        waitFor("계기판 주행거리")
        type("계기판 주행거리", "9000")
        tap("저장")
        waitFor("주행거리를 다시 봐 주세요")
        assertEquals(1, ledger().entries.size)
        tap("그대로 저장")
        waitUntil { it.entries.size == 2 }
    }

    @Test
    fun sharedCardMessageBecomesAFuelRecord() {
        addCar()
        open(
            Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "[Web발신]\n신한카드(1234)승인 홍*동 65,000원(일시불)12/28 18:32 한마음주유소 누적1,234,567원"),
        )
        waitFor("받은 글에서 읽었어요")
        tap("저장")
        waitUntil { it.entries.size == 2 }
        ledger().entries.first { it.kind == EntryKind.FUEL }.run {
            assertEquals(65_000L to "한마음주유소", amount to place)
            assertTrue(date.endsWith("-12-28"))
        }
    }

    @Test
    fun sharingBeforeRegisteringACarIsNotLost() {
        open(Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "승인 30,000원 12/01 10:00 행복주유소"))
        waitFor("내 차 등록하기")
        tap("내 차 등록하기")
        waitFor("차 이름")
        type("차 이름", "모닝")
        tap("등록하기")
        waitFor("받은 글에서 읽었어요")
        tap("저장")
        waitUntil { it.entries.any { e -> e.amount == 30_000L } }
    }

    @Test
    fun changingTheOilFromTheCareListResetsIt() {
        addCar()
        open()
        waitFor("챙길 일")
        tap("챙길 일")
        waitFor("마지막으로 바꾼 때를 몰라요")
        tap("적기")
        waitFor("무엇을 했나요")
        type("계기판 주행거리", "10050")
        tap("저장")
        waitUntil { it.entries.any { e -> e.items == "엔진오일" } }
        waitFor("10,000km 남음")
    }
}
