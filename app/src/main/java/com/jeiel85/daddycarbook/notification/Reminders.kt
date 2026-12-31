package com.jeiel85.daddycarbook.notification

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.jeiel85.daddycarbook.CarApp
import com.jeiel85.daddycarbook.MainActivity
import com.jeiel85.daddycarbook.R
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.data.Settings
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.Days
import kotlinx.coroutines.launch

/** 알람 번호는 종류 × 100000 + id. 주행거리 알림의 id는 차, 나머지는 챙길 일. */
enum class ReminderType(val number: Int) {
    SAME_DAY(1), BEFORE(2), ODOMETER(3);

    fun code(id: Long) = number * 100_000 + id.toInt()

    companion object {
        fun of(code: Int) = entries.firstOrNull { it.number == code / 100_000 }
    }
}

data class ReminderText(val title: String, val body: String)

object Reminders {
    const val CHANNEL_ID = "car_care"
    private const val EXTRA_CODE = "id"
    private const val DAY = 86_400_000L
    const val BEFORE_DAYS = 7
    const val STALE_DAYS = 30

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "챙길 일 알림", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "소모품 교체 시기와 보험·검사 날짜를 알려 줍니다" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** 지금 장부와 설정대로라면 울려야 할 알람(번호 → 시각). 거리로 바꾸는 일은 이 차가 달려 온 속도로 짐작한 날에 울린다. */
    fun plan(ledger: Ledger, settings: Settings, now: Long): Map<Int, Long> = buildMap {
        Book(ledger, Days.ofMillis(now)).cars.forEach { car ->
            car.cares.forEach { s ->
                val day = s.expected ?: return@forEach
                if (settings.notifySameDay) Days.morning(day).takeIf { it > now }?.let { put(ReminderType.SAME_DAY.code(s.care.id), it) }
                if (settings.notifyBefore) Days.morning(Days.plus(day, -BEFORE_DAYS)).takeIf { it > now }?.let { put(ReminderType.BEFORE.code(s.care.id), it) }
            }
            if (settings.notifyOdometer) car.reading?.let { r ->
                Days.morning(Days.plus(r.date, STALE_DAYS)).takeIf { it > now }?.let { put(ReminderType.ODOMETER.code(car.car.id), it) }
            }
        }
    }

    /** 예약된 알람을 장부에 맞춘다. */
    @Synchronized
    fun sync(context: Context, ledger: Ledger, settings: Settings, now: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        val before = prefs.all.mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to (value as Long) } }.toMap()
        val plan = plan(ledger, settings, now)
        // 비정확 알람은 정한 시각보다 늦게 올 수 있다. 시각이 막 지난 알람을 다시 잡으면 오늘 알림이 사라지므로 그대로 둔다.
        val waiting = before.filterValues { it <= now && now - it < DAY }
        (before.keys - plan.keys - waiting.keys).forEach { cancel(context, it) }
        val next = plan - waiting.keys
        next.forEach { (code, at) -> schedule(context, code, at) }
        prefs.edit { clear(); (next + waiting).forEach { (code, at) -> putLong(code.toString(), at) } }
    }

    fun forget(context: Context, code: Int) =
        context.getSharedPreferences("alarms", Context.MODE_PRIVATE).edit { remove(code.toString()) }

    private fun pending(context: Context, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_CODE, code),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(context: Context, code: Int, at: Long) {
        // 정확한 알람 권한이 필요 없는 비정확 알람이다. 정한 시각 전후로 울린다.
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, code))
    }

    private fun cancel(context: Context, code: Int) {
        val intent = pending(context, code)
        context.getSystemService(AlarmManager::class.java).cancel(intent)
        intent.cancel()
    }

    /** 울릴 때 장부를 다시 읽어 글을 만든다. 그사이 끝냈거나, 껐거나, 때가 멀어진 일이면 null. */
    fun text(code: Int, ledger: Ledger, settings: Settings, today: String): ReminderText? {
        val id = (code % 100_000).toLong()
        val cars = Book(ledger, today).cars
        fun care() = cars.firstNotNullOfOrNull { car -> car.cares.firstOrNull { it.care.id == id }?.let { car to it } }
            // 주유를 적으면서 짐작한 날이 뒤로 밀렸으면 울리지 않는다. 새 날짜로 다시 잡힌다.
            ?.takeIf { (_, s) -> s.expected != null && Days.between(today, s.expected) <= BEFORE_DAYS }
        val found = when (ReminderType.of(code)) {
            ReminderType.SAME_DAY -> if (settings.notifySameDay) care() else null
            ReminderType.BEFORE -> if (settings.notifyBefore) care() else null
            ReminderType.ODOMETER -> return cars.firstOrNull { it.car.id == id && settings.notifyOdometer }
                ?.takeIf { it.reading == null || Days.between(it.reading.date, today) >= STALE_DAYS }
                ?.let { ReminderText("${it.car.name} 주행거리를 적어 주세요", "계기판 숫자만 적으면 교체 시기를 다시 짚어 드려요") }
            null -> null
        } ?: return null
        val (car, status) = found
        val name = if (cars.size > 1) "${car.car.name} · ${status.care.name}" else status.care.name
        return ReminderText(name, (if (status.guessed) "지금까지 달린 속도로 보면 곧 바꿀 때예요. " else "") + Cares.left(status))
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, code: Int, text: ReminderText) {
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, code,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(text.body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.body))
            .build()
        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) manager.notify(code, notification)
        else Log.i("Reminders", "알림이 꺼져 있어 $code 를 보이지 않음")
    }

    fun codeOf(intent: Intent): Int = intent.getIntExtra(EXTRA_CODE, 0)
}

/** 브로드캐스트가 끝나기 전에 장부를 읽는다. */
private fun BroadcastReceiver.withLedger(context: Context, work: suspend (CarApp, Ledger) -> Unit) {
    val app = context.applicationContext as CarApp
    val pending = goAsync()
    app.scope.launch {
        try {
            work(app, app.repository.snapshot())
        } catch (e: Exception) {
            // 수신기에는 보여 줄 화면이 없다. 다음에 앱을 열면 다시 맞춘다.
            Log.e("Reminders", "알림을 처리하지 못함", e)
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = Reminders.codeOf(intent)
        withLedger(context) { app, ledger ->
            val settings = app.settings.settings.value
            Reminders.text(code, ledger, settings, Days.today())?.let { Reminders.show(app, code, it) }
            Reminders.forget(app, code)
            app.syncOutside()
        }
    }
}

/** 재부팅과 앱 업데이트로 사라진 알람을 다시 예약한다. */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        withLedger(context) { app, _ -> app.syncOutside() }
    }
}
