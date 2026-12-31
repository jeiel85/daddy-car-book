package com.jeiel85.daddycarbook.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel85.daddycarbook.CarApp
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.Ledger
import com.jeiel85.daddycarbook.data.Settings
import com.jeiel85.daddycarbook.domain.BackupFormatException
import com.jeiel85.daddycarbook.domain.BackupJson
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.Csv
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.FuelMath
import com.jeiel85.daddycarbook.domain.Level
import com.jeiel85.daddycarbook.domain.TableImport
import com.jeiel85.daddycarbook.report.ServiceReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LedgerViewModel(application: Application) : AndroidViewModel(application), LedgerActions {
    private val app = application as CarApp
    private val repository = app.repository
    private val today = MutableStateFlow(Days.today())

    /** 처음 읽는 동안은 null이다. 빈 장부와 구별해 첫 화면이 깜빡이지 않게 한다. */
    val book: StateFlow<Book?> = combine(repository.ledger, today, ::Book)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<Settings> = app.settings.settings

    private val noticeChannel = Channel<Notice>(Channel.BUFFERED)
    val notices = noticeChannel.receiveAsFlow()

    val importState = MutableStateFlow<ImportState?>(null)
    val restoreRequest = MutableStateFlow<RestoreRequest?>(null)
    val canUndoRestore = MutableStateFlow(false)

    val request = MutableStateFlow<Request?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            canUndoRestore.value = runCatching { app.files.safetyCopy() != null }.getOrDefault(false)
            runCatching { app.syncOutside() }
                .onFailure { Log.e(TAG, "알람을 맞추지 못함", it) }
        }
    }

    /** 앱을 열어 둔 채 날이 바뀌면 남은 날을 다시 센다. */
    fun refreshToday() { today.value = Days.today() }

    private fun work(failure: String, onFailure: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, failure, e)
                val reason = if (e is BackupFormatException) e.message.orEmpty() else failure
                noticeChannel.send(Notice(reason))
                onFailure()
            }
        }
    }

    /** 장부를 바꾸는 일. 끝나면 백업할 것이 생겼다고 적고 알림과 위젯을 맞춘다. */
    private fun write(failure: String = "저장하지 못했어요", onFailure: () -> Unit = {}, block: suspend () -> Unit) =
        work(failure, onFailure) {
            block()
            withContext(Dispatchers.IO) {
                app.settings.update { it.copy(lastChangeAt = System.currentTimeMillis()) }
                app.syncOutside()
            }
        }

    private suspend fun say(text: String, undo: (() -> Unit)? = null) = noticeChannel.send(Notice(text, undo))

    override fun selectCar(id: Long) = work("차를 바꾸지 못했어요") {
        app.settings.update { it.copy(carId = id) }
        withContext(Dispatchers.IO) { app.syncOutside() }
    }

    override fun addCar(car: Car, date: String, odometer: Int?, cares: List<Care>, done: () -> Unit, failed: () -> Unit) = write(onFailure = failed) {
        val id = repository.addCar(car, date, odometer, cares)
        app.settings.update { it.copy(carId = id) }
        done()
    }

    override fun updateCar(car: Car, done: () -> Unit, failed: () -> Unit) = write(onFailure = failed) { repository.updateCar(car); done() }

    override fun deleteCar(car: Car) = write("지우지 못했어요") {
        val removed = repository.deleteCar(car)
        say("${car.name}의 기록 ${removed.entries.size}건을 지웠어요") { write("되돌리지 못했어요") { repository.putBack(removed) } }
    }

    override fun saveEntry(entry: Entry, done: () -> Unit, failed: () -> Unit) = write(onFailure = failed) {
        val before = car(entry.carId).ready()
        val id = repository.saveEntry(entry)
        done()
        val after = car(entry.carId)
        // 방금 적은 것으로 새로 알게 된 것을 바로 알려 준다.
        val news = listOfNotNull(
            after.segmentOf[id]?.takeIf { entry.id == 0L }?.let { "이번 연비 ${FuelMath.one(it.efficiency)}km/${after.unit}" },
            (after.ready() - before).takeIf { it.isNotEmpty() }?.let { "${it.joinToString(", ")} 바꿀 때가 됐어요" },
        )
        if (news.isNotEmpty()) say(news.joinToString(". "))
    }

    private suspend fun car(id: Long): CarBook = withContext(Dispatchers.Default) { Book(repository.snapshot(), today.value).cars.first { it.car.id == id } }

    private fun CarBook.ready(): Set<String> = cares.filter { it.level == Level.OVERDUE && !it.care.fixed }.map { it.care.name }.toSet()

    override fun deleteEntry(entry: Entry) = write("지우지 못했어요") {
        repository.deleteEntry(entry)
        say("기록을 지웠어요") { write("되돌리지 못했어요") { repository.restoreEntry(entry) } }
    }

    override fun saveCare(care: Care, done: () -> Unit, failed: () -> Unit) = write(onFailure = failed) { repository.saveCare(care); done() }

    override fun completeCare(care: Care) = write {
        val next = Cares.complete(care, today.value)
        repository.saveCare(next)
        say(if (next.isDone) "끝낸 일로 옮겼어요" else "다음은 ${Days.dotted(next.dueDate)}이에요") { write("되돌리지 못했어요") { repository.saveCare(care) } }
    }

    override fun deleteCare(care: Care) = write("지우지 못했어요") {
        repository.deleteCare(care)
        say("${care.name} 챙기기를 지웠어요") { write("되돌리지 못했어요") { repository.restoreCare(care) } }
    }

    override fun updateSettings(change: (Settings) -> Settings) {
        val before = settings.value
        app.settings.update(change)
        val after = settings.value
        if (before.notifyBefore != after.notifyBefore || before.notifySameDay != after.notifySameDay || before.notifyOdometer != after.notifyOdometer) {
            work("알림을 바꾸지 못했어요") { withContext(Dispatchers.IO) { app.syncOutside() } }
        }
    }

    override fun chooseBackupFile(uri: Uri) = work("백업 파일을 만들지 못했어요") {
        withContext(Dispatchers.IO) {
            // 지속 권한을 주지 않는 저장소도 있다. 그런 곳은 나중에 쓰다 실패하면 화면에 알린다.
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.onFailure { Log.w(TAG, "지속 권한을 받지 못함", it) }
            app.settings.update { it.copy(backupUri = uri.toString(), backupName = app.files.displayName(uri), lastBackupAt = 0, backupError = "") }
        }
        backUp()
    }

    override fun stopAutoBackup() {
        app.settings.update { it.copy(backupUri = "", backupName = "", lastBackupAt = 0, backupError = "") }
    }

    override fun backUpNow() = work("백업하지 못했어요") { backUp() }

    private suspend fun backUp() {
        val ok = withContext(Dispatchers.IO) { app.backUp(force = true) }
        say(
            when {
                ok -> "백업했어요"
                settings.value.backupError.isNotEmpty() -> settings.value.backupError
                else -> "아직 백업할 기록이 없어요. 기록이 생기면 이 파일에 저장할게요"
            }
        )
    }

    override fun openBackup(uri: Uri) = work("백업 파일을 읽지 못했어요") {
        restoreRequest.value = withContext(Dispatchers.IO) {
            RestoreRequest(app.files.displayName(uri), BackupJson.read(String(app.files.read(uri), Charsets.UTF_8)))
        }
    }

    override fun confirmRestore() {
        val request = restoreRequest.value ?: return
        restoreRequest.value = null
        write("복원하지 못했어요. 장부는 그대로예요") {
            withContext(Dispatchers.IO) {
                val current = repository.snapshot()
                if (!current.isEmpty) app.files.saveSafetyCopy(current, System.currentTimeMillis())
                repository.replaceAll(request.ledger)
                canUndoRestore.value = !current.isEmpty
            }
            say("기록 ${request.ledger.entries.size}건을 되살렸어요")
        }
    }

    override fun cancelRestore() { restoreRequest.value = null }

    override fun undoRestore() = write("되돌리지 못했어요") {
        withContext(Dispatchers.IO) {
            val before = app.files.safetyCopy() ?: throw BackupFormatException("되돌릴 장부가 없어요")
            repository.replaceAll(before)
            app.files.deleteSafetyCopy()
            canUndoRestore.value = false
        }
        say("복원하기 전 장부로 돌아왔어요")
    }

    override fun exportCsv(uri: Uri) = work("파일로 내보내지 못했어요") {
        val count = withContext(Dispatchers.IO) {
            val ledger = repository.snapshot()
            app.files.write(uri, Csv.write(ledger).toByteArray())
            ledger.entries.size
        }
        say("기록 ${count}건을 내보냈어요")
    }

    override fun exportReport(uri: Uri, carId: Long, withCost: Boolean) = work("PDF를 만들지 못했어요") {
        withContext(Dispatchers.IO) {
            val car = Book(repository.snapshot(), today.value).cars.first { it.car.id == carId }
            app.files.write(uri, ServiceReport.pdf(app, car, withCost))
        }
        say("정비 이력을 PDF로 저장했어요")
    }

    override fun openImport(uri: Uri) = work("파일을 읽지 못했어요") {
        importState.value = withContext(Dispatchers.IO) {
            val name = app.files.displayName(uri)
            try {
                ImportState(name, TableImport.read(app.files.read(uri), Days.today()))
            } catch (e: BackupFormatException) {
                ImportState(name, null, e.message.orEmpty())
            } catch (e: Exception) {
                Log.w(TAG, "표를 읽지 못함", e)
                ImportState(name, null, "이 파일은 읽을 수 없어요. 엑셀(.xlsx)이나 CSV로 저장해 주세요")
            }
        }
    }

    override fun confirmImport(carId: Long, done: () -> Unit, failed: () -> Unit) {
        val preview = importState.value?.preview ?: return
        write("가져오지 못했어요. 장부는 그대로예요", failed) {
            val result = repository.importRows(preview.rows, carId)
            closeImport()
            say("${result.added}건을 가져왔어요" + if (result.duplicates > 0) ". 이미 있는 ${result.duplicates}건은 건너뛰었어요" else "")
            done()
        }
    }

    override fun closeImport() { importState.value = null }

    override fun clearAll() = write("지우지 못했어요") {
        withContext(Dispatchers.IO) {
            repository.replaceAll(Ledger())
            app.files.deleteSafetyCopy()
            canUndoRestore.value = false
        }
        say("장부를 모두 지웠어요")
    }

    override fun notify(text: String) { noticeChannel.trySend(Notice(text)) }

    private companion object {
        const val TAG = "Ledger"
    }
}
