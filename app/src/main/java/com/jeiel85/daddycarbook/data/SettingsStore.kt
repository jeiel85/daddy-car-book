package com.jeiel85.daddycarbook.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** 지금 보고 있는 차. 없거나 지웠으면 첫 차를 본다. */
    val carId: Long = 0,
    val notifyBefore: Boolean = true,
    val notifySameDay: Boolean = true,
    /** 한 달 넘게 주행거리를 적지 않으면 알린다. */
    val notifyOdometer: Boolean = false,
    /** 자동 백업이 쓰는 파일. 비어 있으면 자동 백업을 하지 않는다. */
    val backupUri: String = "",
    val backupName: String = "",
    val lastBackupAt: Long = 0,
    val backupError: String = "",
    /** 장부를 마지막으로 바꾼 때. [lastBackupAt]보다 뒤면 백업할 것이 있다. */
    val lastChangeAt: Long = 0,
) {
    val needsBackup: Boolean get() = lastChangeAt > lastBackupAt
}

class SettingsStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val flow = MutableStateFlow(read())
    val settings: StateFlow<Settings> = flow

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(flow.value)
        prefs.edit {
            putString("theme", next.theme.name)
            putLong("carId", next.carId)
            putBoolean("notifyBefore", next.notifyBefore)
            putBoolean("notifySameDay", next.notifySameDay)
            putBoolean("notifyOdometer", next.notifyOdometer)
            putString("backupUri", next.backupUri)
            putString("backupName", next.backupName)
            putLong("lastBackupAt", next.lastBackupAt)
            putString("backupError", next.backupError)
            putLong("lastChangeAt", next.lastChangeAt)
        }
        flow.value = next
    }

    private fun read() = Settings(
        theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM,
        carId = prefs.getLong("carId", 0),
        notifyBefore = prefs.getBoolean("notifyBefore", true),
        notifySameDay = prefs.getBoolean("notifySameDay", true),
        notifyOdometer = prefs.getBoolean("notifyOdometer", false),
        backupUri = prefs.getString("backupUri", "").orEmpty(),
        backupName = prefs.getString("backupName", "").orEmpty(),
        lastBackupAt = prefs.getLong("lastBackupAt", 0),
        backupError = prefs.getString("backupError", "").orEmpty(),
        lastChangeAt = prefs.getLong("lastChangeAt", 0),
    )

    companion object {
        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore = instance ?: synchronized(this) {
            instance ?: SettingsStore(context.applicationContext).also { instance = it }
        }
    }
}
