package com.jeiel85.daddycarbook.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.jeiel85.daddycarbook.CarApp
import com.jeiel85.daddycarbook.MainActivity
import com.jeiel85.daddycarbook.R
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.data.Settings
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.FuelMath
import com.jeiel85.daddycarbook.domain.Level
import kotlinx.coroutines.launch

/** 보고 있는 차의 연비와 가장 급한 일. */
class CarWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as CarApp
        val pending = goAsync()
        app.scope.launch {
            try {
                update(app, app.repository.snapshot(), app.settings.settings.value)
            } catch (e: Exception) {
                Log.e("CarWidget", "위젯을 그리지 못함", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun update(context: Context, ledger: Ledger, settings: Settings) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, CarWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context, ledger, settings))
        }

        fun views(context: Context, ledger: Ledger, settings: Settings): RemoteViews {
            val car = Book(ledger, Days.today()).car(settings.carId)
            val next = car?.cares?.firstOrNull { it.level != Level.UNKNOWN }
            return RemoteViews(context.packageName, R.layout.widget_car).apply {
                setTextViewText(R.id.widget_name, car?.car?.name ?: context.getString(R.string.widget_label))
                setTextViewText(R.id.widget_efficiency, car?.average?.let { "${FuelMath.one(it)} km/${car.unit}" }.orEmpty())
                setTextViewText(
                    R.id.widget_care,
                    when {
                        car == null -> context.getString(R.string.widget_empty)
                        next == null -> "다음에 챙길 일이 아직 없어요"
                        else -> "${next.care.name}\n${Cares.left(next)}"
                    },
                )
                setTextViewText(R.id.widget_fuel, "${car?.car?.fuel?.verb ?: "주유"} 적기")
                setOnClickPendingIntent(R.id.widget_root, open(context, 1, Intent.ACTION_MAIN))
                setOnClickPendingIntent(R.id.widget_fuel, open(context, 2, MainActivity.ACTION_FUEL))
            }
        }

        private fun open(context: Context, code: Int, action: String): PendingIntent = PendingIntent.getActivity(
            context, code, Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
