package com.jeiel85.daddycarbook.viewmodel

import android.net.Uri
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.data.Settings
import com.jeiel85.daddycarbook.domain.ImportPreview

/** 화면 아래에 잠깐 뜨는 알림. [undo]가 있으면 되돌리기 단추가 붙는다. */
class Notice(val text: String, val undo: (() -> Unit)? = null)

data class ImportState(val fileName: String, val preview: ImportPreview?, val error: String = "")

data class RestoreRequest(val fileName: String, val ledger: Ledger)

/** 앱 밖에서 들어온 부탁. 공유받은 글이거나, 바로가기·위젯이 연 화면. */
sealed interface Request {
    data class Shared(val text: String) : Request
    data object Fuel : Request
    data object Odometer : Request
}

/** 화면이 부탁할 수 있는 일. 저장이 실패하면 done을 부르지 않고 알림을 띄운 뒤 failed를 부른다. */
interface LedgerActions {
    fun selectCar(id: Long)
    fun addCar(car: Car, date: String, odometer: Int?, cares: List<Care>, done: () -> Unit, failed: () -> Unit)
    fun updateCar(car: Car, done: () -> Unit, failed: () -> Unit)
    fun deleteCar(car: Car)
    fun saveEntry(entry: Entry, done: () -> Unit, failed: () -> Unit)
    fun deleteEntry(entry: Entry)
    fun saveCare(care: Care, done: () -> Unit, failed: () -> Unit)
    fun completeCare(care: Care)
    fun deleteCare(care: Care)

    fun updateSettings(change: (Settings) -> Settings)
    fun chooseBackupFile(uri: Uri)
    fun stopAutoBackup()
    fun backUpNow()
    fun openBackup(uri: Uri)
    fun confirmRestore()
    fun cancelRestore()
    fun undoRestore()
    fun exportCsv(uri: Uri)
    fun exportReport(uri: Uri, carId: Long, withCost: Boolean)
    fun openImport(uri: Uri)
    fun confirmImport(carId: Long, done: () -> Unit, failed: () -> Unit)
    fun closeImport()
    fun clearAll()
    fun notify(text: String)
}
