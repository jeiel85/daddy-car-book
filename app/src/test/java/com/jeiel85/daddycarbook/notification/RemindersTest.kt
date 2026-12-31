package com.jeiel85.daddycarbook.notification

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.data.Settings
import com.jeiel85.daddycarbook.domain.Cares
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RemindersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val settings = Settings()
    private val insurance = Care(5, 1, Cares.INSURANCE, fixed = true, everyMonths = 12, dueDate = "2027-03-10")
    private val oil = Care(6, 1, "엔진오일", everyKm = 10_000)
    private val ledger = Ledger(listOf(Car(1, "아반떼")), listOf(Entry(1, 1, EntryKind.SERVICE, "2026-07-01", 20_000, items = "엔진오일"), Entry(2, 1, EntryKind.ODO, "2026-12-28", 29_000)), listOf(insurance, oil))

    private fun at(year: Int, month: Int, day: Int, hour: Int) = Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, 0) }.timeInMillis
    private val now = at(2026, 12, 31, 12)
    private fun scheduled() = alarms.scheduledAlarms.map { it.triggerAtMs }.sorted()

    @Test
    fun weekBeforeAndSameDayForDatesAndForGuessedDistance() {
        Reminders.sync(context, ledger, settings, now)
        assertEquals(listOf(at(2027, 1, 10, 9), at(2027, 1, 17, 9), at(2027, 3, 3, 9), at(2027, 3, 10, 9)), scheduled())
    }

    @Test
    fun recordingTheServiceMovesTheAlarmAndRemovingCancelsIt() {
        Reminders.sync(context, ledger, settings, now)
        val changed = ledger.copy(entries = ledger.entries + Entry(3, 1, EntryKind.SERVICE, "2026-12-31", 29_100, items = "엔진오일"))
        Reminders.sync(context, changed, settings, now)
        assertEquals(false, at(2027, 1, 17, 9) in scheduled())
        Reminders.sync(context, Ledger(), settings, now)
        assertEquals(emptyList<Long>(), scheduled())
    }

    @Test
    fun staleOdometerIsOptIn() {
        val only = ledger.copy(cares = emptyList())
        assertEquals(emptyMap<Int, Long>(), Reminders.plan(only, settings, now))
        assertEquals(listOf(at(2027, 1, 27, 9)), Reminders.plan(only, settings.copy(notifyOdometer = true), now).values.toList())
    }

    @Test
    fun textIsMadeFromTheLedgerAsItIsWhenItRings() {
        val before = ReminderType.BEFORE.code(5)
        assertEquals(ReminderText(Cares.INSURANCE, "7일 남음"), Reminders.text(before, ledger, settings, "2027-03-03"))
        assertNull(Reminders.text(before, ledger, settings.copy(notifyBefore = false), "2027-03-03"))
        assertNull(Reminders.text(before, ledger.copy(cares = listOf(insurance.copy(isDone = true))), settings, "2027-03-03"))
        assertNull(Reminders.text(before, ledger.copy(cares = listOf(insurance.copy(dueDate = "2028-03-10"))), settings, "2027-03-03"))
        assertNotNull(Reminders.text(ReminderType.SAME_DAY.code(6), ledger, settings, "2027-01-17"))
        // 알리려던 사이에 엔진오일을 갈았으면 울리지 않는다.
        val changed = ledger.copy(entries = ledger.entries + Entry(3, 1, EntryKind.SERVICE, "2027-01-15", 29_800, items = "엔진오일"))
        assertNull(Reminders.text(ReminderType.SAME_DAY.code(6), changed, settings, "2027-01-17"))
    }

    @Test
    fun carNameIsShownOnlyWhenThereAreSeveral() {
        val two = ledger.copy(cars = ledger.cars + Car(2, "카니발"))
        assertEquals("아반떼 · ${Cares.INSURANCE}", Reminders.text(ReminderType.SAME_DAY.code(5), two, settings, "2027-03-10")!!.title)
    }
}
